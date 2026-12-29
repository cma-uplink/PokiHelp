package app.pokihelp.feature.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.NoTeamHistory
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryRecorder
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.history.TeamUndo
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.AnalysisRunner
import app.pokihelp.feature.teams.page.Conditions
import app.pokihelp.feature.teams.page.DamagePair
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.followed
import app.pokihelp.feature.teams.page.withSlotsSwapped
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SlotView(
    val slot: TeamSlot,
    val species: Species?,
    val stats: Stats?,
    val itemName: String?,
    val moves: List<Move?>,
    val abilities: List<Ability> = emptyList(),
    val learnable: List<Move> = emptyList(),
    val form: Species? = null, // what it battles as: the Mega its stone makes, else the species
    val megaAbility: Ability? = null, // the Mega's own ability while [form] is a Mega
    val stones: Set<String> = emptySet(), // the Mega Stones its species can use: the only ones its item list offers
    val stoneNote: String? = null, // why the held stone does nothing, when it belongs to another Pokémon
)

data class TeamEditorUiState(
    val team: Team,
    val slots: List<SlotView>,
    val roster: List<Species>,
    val items: List<Item>,
    val rules: Rules,
    val megaTypes: Map<String, List<String>> = emptyMap(), // Mega Stone id to the Mega's types: the stone icon's colours
    val notInChampionsItems: Set<String> = emptySet(), // greyed out in the item sheet
)

sealed interface TeamEditorScreenState {
    data object Loading : TeamEditorScreenState
    data object Missing : TeamEditorScreenState
    /** The team store itself couldn't be read (see TeamsState.error). */
    data object Unreadable : TeamEditorScreenState
    data class Ready(val ui: TeamEditorUiState) : TeamEditorScreenState
}

fun buildEditorState(
    team: Team, data: GameData, roster: List<Species> = teamRoster(data), items: List<Item> = data.items.sortedBy { it.name },
): TeamEditorUiState {
    val slots = team.slots.map { s ->
        val species = s.speciesId?.let(data.speciesById::get)
        val form = battleSpecies(data, s)
        SlotView(
            slot = s,
            species = species,
            stats = slotStats(data, s, form),
            itemName = s.item?.let { data.itemsById[it]?.name ?: it },
            moves = s.moves.map { m -> m?.let(data.movesById::get) },
            abilities = species?.let { abilityIds(it).map { id -> data.abilitiesById[id] ?: Ability(id, id, "") } }.orEmpty(),
            learnable = species?.let { learnableMoves(data, it) }.orEmpty(),
            form = form,
            megaAbility = form?.takeIf { it.isMega }?.abilities?.slot0?.let { data.abilitiesById[it] ?: Ability(it, it, "") },
            stones = species?.let { ownStones(data, it) }.orEmpty(),
            stoneNote = unusableStoneNote(data, s),
        )
    }
    return TeamEditorUiState(
        team = team,
        slots = slots,
        roster = roster,
        items = items,
        rules = data.rules,
        megaTypes = megaTypesByItem(data.species),
        notInChampionsItems = data.notInChampionsItems,
    )
}

/** Everything the editor can ask for. Default bodies let previews pass `object : TeamEditorActions {}`. */
interface TeamEditorActions {
    fun onRename(name: String) {}
    fun onSpecies(slot: Int, id: String) {}
    fun onClearSlot(slot: Int) {}
    fun onAbility(slot: Int, id: String) {}
    fun onItem(slot: Int, id: String?) {}
    /** The user's own Pokémon is shiny or not; an empty slot stays as it is. */
    fun onShiny(slot: Int, on: Boolean) {}
    fun onNature(slot: Int, nature: Nature) {}
    fun onSp(slot: Int, stat: Stat, value: Int) {}
    fun onMove(slot: Int, index: Int, id: String?) {}
    /** Locks move place [place] (0-3) so tips and "Use all" leave it; only a filled place can be kept. */
    fun onKeep(slot: Int, place: Int, on: Boolean) {}
    /** The chosen move at place [from] (0-3) goes where the one at place [to] is; its lock goes with it ([slotWithMovesReordered]). */
    fun onMoveOrder(slot: Int, from: Int, to: Int) {}
    fun onNote(text: String) {}
    /** Replaces slot [slot] whole, e.g. with an owned build or a suggestion; nothing of the old slot is kept. */
    fun onApplySlot(slot: Int, value: TeamSlot) {}
    /** Replaces the whole team (a fix or a restored version); the editor's own team id is kept. */
    fun onReplaceTeam(team: Team) {}
    /** Two slots change places. */
    fun onSwap(a: Int, b: Int) {}
    /** Undo of a removal: [removed] goes back to [slot], or to the first empty one when somebody sits there now. False when the team is full. */
    /** Null when it is back; else what to tell the player. */
    fun onPutBack(slot: Int, removed: TeamSlot): String? = null
    fun onUndo() {}
    fun onRedo() {}
}

/**
 * The team page's foesRefresh: emits when either format's top list of the chosen size ([count]) changes (ids, source, top sets),
 * and when live ranks arrive or are rebuilt. The ranks term matters: ranks with no sets yet leave the list on Smogon, and only
 * this emission makes the page ask for their sets again. A set merged for another species (a Pokémon page visit) emits nothing.
 * The list goes live only once all of its [count] have sets, so the size is read here too, not only by topFoes.
 */
fun threatsRefresh(meta: MetaRepository, data: GameData, samples: SampleRepository, count: Flow<Int> = flowOf(TOP_THREATS)): Flow<Any?> =
    combine(meta.usage, meta.liveChanges, count) { _, _, n ->
        listOf(true, false).map { d ->
            meta.topThreats(d, data, samples, n).let { t -> listOf(n, t.ids, t.label, t.updated, t.ids.map { usageMon(t.format, it) }, meta.liveNow(d)?.updated) }
        }
    }.distinctUntilChanged()

/** Where the open tab is remembered, per team id. */
interface TeamTabMemory {
    suspend fun load(teamId: String): TeamTab?
    suspend fun save(teamId: String, tab: TeamTab)
}

object NoTabMemory : TeamTabMemory {
    override suspend fun load(teamId: String): TeamTab? = null
    override suspend fun save(teamId: String, tab: TeamTab) {}
}

/** The folder this team is in, and every folder with how many teams it holds. */
data class TeamFolderState(val current: String?, val counts: Map<String, Int> = emptyMap())

/**
 * Edits one team in memory so sliders and typing stay instant, and hands every change to the app-wide [TeamSaver],
 * which writes the newest copy, retries failures and keeps unsaved edits for the next editor that opens this team.
 */
class TeamEditorViewModel(
    /** The game data the page opened with; the page draws with it too, so a data update can't split them. */
    val data: GameData,
    private val store: TeamsStore,
    private val saver: TeamSaver,
    private val teamId: String,
    format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES),
    private val history: TeamHistoryRecorder = NoTeamHistory,
    edits: Flow<Team> = emptyFlow(), // TeamEditBus.edits: changes made on other screens
    private val topFoes: (doubles: Boolean, n: Int) -> Foes.Top = { _, _ -> Foes.Top(emptyList()) }, // the top n: real usage order per format, else the samples
    foesRefresh: Flow<Any?> = flowOf(Unit), // each emission (a new usage file, live sets arriving) re-reads topFoes
    /** MetaRepository.loadLiveSets: the live top n's sets, asked once per format and size while the page shows the top list; false: no live ranks yet. */
    private val loadThreats: suspend (doubles: Boolean, n: Int) -> Boolean = { _, _ -> true },
    /** Preferences.teamFoeCount: how many top Pokémon Threats, Speed and Damage check against (TEAM_FOE_COUNTS). */
    foesCount: Flow<Int> = flowOf(TEAM_FOE_COUNT_DEFAULT),
    /** Preferences.setTeamFoeCount. */
    private val saveFoesCount: suspend (Int) -> Unit = {},
    brains: Flow<TeamBrain?> = flowOf(null),
    runner: AnalysisRunner = AnalysisRunner(),
    private val tabs: TeamTabMemory = NoTabMemory,
    private val appScope: CoroutineScope? = null, // outlives the page, for the delete; null: the page's own
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
) : ViewModel(), TeamEditorActions {
    private val undo = TeamUndo()
    val canUndo: StateFlow<Boolean> = undo.canUndo
    val canRedo: StateFlow<Boolean> = undo.canRedo
    private val roster = teamRoster(data)
    private val rosterIds = roster.mapTo(HashSet()) { it.id }
    private val _state = MutableStateFlow<TeamEditorScreenState>(TeamEditorScreenState.Loading)
    val state: StateFlow<TeamEditorScreenState> = _state.asStateFlow()

    private val _tab = MutableStateFlow(TeamTab.SUMMARY)
    /** The open tab, remembered per team. */
    val tab: StateFlow<TeamTab> = _tab.asStateFlow()
    private val foeTeam = MutableStateFlow<Foes.Team?>(null)
    private val foeEdits = MutableStateFlow<Map<String, TeamSlot>>(emptyMap())
    private val threatsAsked = java.util.concurrent.ConcurrentHashMap.newKeySet<Pair<Boolean, Int>>() // formats and sizes whose live sets were asked for
    private val counts = foesCount.map { it.takeIf { n -> n in TEAM_FOE_COUNTS } ?: TEAM_FOE_COUNT_DEFAULT }.catch { emit(TEAM_FOE_COUNT_DEFAULT) }.distinctUntilChanged()

    /** How many top Pokémon the top list holds, for the Check against sheet. */
    val foeCount: StateFlow<Int> = counts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TEAM_FOE_COUNT_DEFAULT)
    private val _pair = MutableStateFlow(DamagePair())
    /** What Damage was asked to show. It is kept here, so quick choices add up and the member follows its card. */
    val pair: StateFlow<DamagePair> = _pair.asStateFlow()

    /** What the tabs show, worked out off the main thread while a tab is on screen; null until the first part is ready. */
    val analysis: StateFlow<TeamAnalysis?> = runner.run(
        combine(
            _state.map { (it as? TeamEditorScreenState.Ready)?.ui?.team?.slots }.filterNotNull().distinctUntilChanged(),
            combine(format.catch { emit(BattleFormat.DOUBLES) }, foesRefresh.catch { emit(Unit) }, foeTeam, foeEdits, counts) { f, _, team, edits, n ->
                (f == BattleFormat.DOUBLES).let { doubles ->
                    if (team == null) askThreats(doubles, n)
                    doubles to (team ?: topFoes(doubles, n)).withEdits(edits)
                }
            }.flowOn(work), // the sample list may be read from a file; 50 foes' sets are built here too, never on the main thread
            // Off the main thread, and nobody waits for it: until the first brain comes the grade is "on its way".
            brains.catch { emit(null) }.map { it to false }.onStart { emit(null to true) }.flowOn(work),
            _pair,
        ) { slots, (doubles, foes), (brain, pending), pair -> AnalysisInput(data, rosterIds, slots, doubles, brain, foes, pair, pending) }.distinctUntilChanged(),
        _tab,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Asks for the live top [n]'s sets once per format and size for this page, outside the analysis so a tab switch or an edit
     * never cancels or repeats it; the answer comes back through foesRefresh. A bigger size asks for the ones still missing; a
     * smaller one is a prefix of a list already asked for, so nothing new goes out.
     */
    private fun askThreats(doubles: Boolean, n: Int) {
        val key = doubles to n
        if (!threatsAsked.add(key)) return
        (appScope ?: viewModelScope).launch {
            // No live ranks yet (app start, offline): asked again on the next refresh, which the ranks' arrival sends.
            val had = try { loadThreats(doubles, n) } catch (e: CancellationException) { throw e } catch (e: Exception) { true } // the Smogon list stays
            if (!had) threatsAsked.remove(key)
        }
    }

    fun onTab(tab: TeamTab) {
        _jumpedFrom.value = null // a tab picked by hand: Back leaves the page again
        tabPicked = true
        _tab.value = tab
        viewModelScope.launch { tabs.save(teamId, tab) }
    }

    private val _jumpedFrom = MutableStateFlow<TeamTab?>(null)
    /** The tab a link on another tab came from (a Threats row opens Damage); Back goes back there instead of leaving the page. */
    val jumpedFrom: StateFlow<TeamTab?> = _jumpedFrom.asStateFlow()

    /** A link on the open tab opens [to]; Back then returns to the open tab. */
    fun onJump(to: TeamTab) {
        val from = _tab.value
        onTab(to)
        _jumpedFrom.value = from.takeIf { it != to }
    }

    /** Back after [onJump]: true when it went back to the tab the link came from, false when the page should close. */
    fun onJumpBack(): Boolean {
        val from = _jumpedFrom.value ?: return false
        onTab(from)
        return true
    }

    /** The foes Threats, Speed and Damage share: one team, or null for the format's top list. */
    fun onFoes(team: Foes.Team?) {
        foeEdits.value = emptyMap()
        foeTeam.value = team
        _pair.update { it.copy(foe = null) }
    }

    /**
     * The top list's size, one of [TEAM_FOE_COUNTS], saved for every team page. It also switches to the top list when a team was
     * chosen; on the top list, Damage keeps its foe and changed sets (a smaller list is a prefix of the bigger one).
     */
    fun onFoesCount(n: Int) {
        if (n !in TEAM_FOE_COUNTS) return
        if (foeTeam.value != null) onFoes(null)
        (appScope ?: viewModelScope).launch { saveFoesCount(n) } // a page closed right after still saves it
    }

    /** [key]: a [app.pokihelp.feature.teams.page.Foe.key]. */
    fun onFoe(key: String) = _pair.update { it.copy(foe = key) }

    fun onMine(slot: Int) = _pair.update { it.copy(mine = slot) }

    fun onConditions(value: Conditions) = _pair.update { it.copy(conditions = value) }

    /** The foe named [key] is judged by [set] everywhere; null puts back the set it came with. Kept until the foes change. */
    fun onFoeSet(key: String, set: TeamSlot?) = foeEdits.update { if (set == null) it - key else it + (key to set) }

    private var tabPicked = false

    /** Every folder in use, and this team's: the stored one always wins over an editor copy's. */
    val folders: StateFlow<TeamFolderState> = store.teams.map { s -> TeamFolderState(s.teams.firstOrNull { it.id == teamId }?.folder, folderCounts(s.teams.map { it.folder })) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TeamFolderState(null))

    /** Moves this team into [folder] (cleaned; blank is No folder). */
    fun onMoveToFolder(folder: String, onMoved: (from: String?, to: String?) -> Unit = { _, _ -> }, onFailed: () -> Unit) {
        val to = cleanFolderName(folder)
        viewModelScope.launch {
            var from: String? = null
            if (!written { list -> from = list.firstOrNull { it.id == teamId }?.folder; list.map { teamMovedTo(it, teamId, to) } }) onFailed()
            else if (from != to) onMoved(from, to)
        }
    }

    /** Undo for a move; a team moved again since stays where it is. */
    fun onUndoMove(from: String?, to: String?, onFailed: () -> Unit) {
        viewModelScope.launch { if (!written { list -> list.map { moveUndone(it, teamId, from, to) } }) onFailed() }
    }

    /** "Try again" on the line that says a change could not be saved. */
    fun onRetrySave() = saver.retryNow()

    private var deleted = false // the page may still be fading out

    /**
     * Deletes this team, also when the page is left meanwhile. [onDeleted] gets the copy for Undo and answers whether the page is
     * closing; a page that stays (the app was in the background) says the team is gone.
     */
    fun onDelete(onDeleted: (RemovedTeam) -> Boolean, onFailed: () -> Unit) {
        (appScope ?: viewModelScope).launch {
            var removed: RemovedTeam? = null
            val ok = written { list -> removedFrom(list, teamId, saver.pending.value[teamId])?.let { (rest, gone) -> removed = gone; rest } ?: list }
            if (!ok) { onFailed(); return@launch }
            deleted = true
            if (removed?.let(onDeleted) != true) _state.value = TeamEditorScreenState.Missing
        }
    }

    private suspend fun written(change: (List<Team>) -> List<Team>): Boolean =
        try { store.update(change) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }

    private val items = data.items.sortedBy { it.name }
    val saveFailed: StateFlow<Boolean> = saver.failing.map { teamId in it }.stateIn(viewModelScope, SharingStarted.Eagerly, teamId in saver.failing.value)

    init {
        viewModelScope.launch {
            tabs.load(teamId)?.let { if (!tabPicked) _tab.value = it }
            tabs.save(teamId, _tab.value) // opened now: the kept tabs are also the order "Add to team" lists the teams in
        }
        viewModelScope.launch {
            val s = store.teams.first()
            // An unsaved copy from an earlier editor wins over the stored one, unless the team was deleted.
            val team = s.teams.firstOrNull { it.id == teamId }?.let { saver.pending.value[teamId] ?: it }
            _state.value = when {
                team != null -> TeamEditorScreenState.Ready(build(team)).also { history.onOpened(team) }
                s.error -> TeamEditorScreenState.Unreadable
                else -> TeamEditorScreenState.Missing
            }
            // This editor can stay alive on another tab's back stack: a rename from the Teams list wins over the name it loaded.
            store.teams.collect { s -> adoptListName(s.teams.firstOrNull { it.id == teamId } ?: return@collect) }
        }
        // Off-editor changes go through edit(), so they get undo, history and the normal save, and no stale copy wins.
        viewModelScope.launch { edits.filter { it.id == teamId }.collect { incoming -> edit { incoming } } }
    }

    /** The newest name is the saver's pending copy (list renames update it) or else the stored one; trimmed, as saved. */
    private fun adoptListName(stored: Team) {
        val now = (_state.value as? TeamEditorScreenState.Ready)?.ui?.team ?: return
        val name = saver.pending.value[teamId]?.name ?: stored.name
        if (name == now.name.trim()) return
        _state.value = TeamEditorScreenState.Ready(build(now.copy(name = name)))
        undo.rename(name) // or an undo would put the old name back and save it over the rename
    }

    private fun build(team: Team) = buildEditorState(team, data, roster, items)

    /** [key] lets undo merge a run of edits to one thing (`sp:<slot>:<stat>`, `name`, `note`); [record] is false for undo/redo. */
    private fun edit(key: String? = null, record: Boolean = true, change: (Team) -> Team) {
        if (deleted) return
        val now = (_state.value as? TeamEditorScreenState.Ready)?.ui?.team ?: return
        val next = change(now)
        if (next == now) return
        _state.value = TeamEditorScreenState.Ready(build(next))
        _pair.update { it.copy(mine = followed(it.mine, now.slots, next.slots)) }
        if (record) undo.record(now, next, key)
        val saved = next.copy(name = next.name.trim()) // trimmed only in storage, so typing a space still works
        saver.save(saved)
        history.onEdited(saved)
    }

    private fun editSlot(i: Int, key: String? = null, change: (TeamSlot) -> TeamSlot) =
        edit(key) { t -> if (i !in t.slots.indices) t else t.copy(slots = t.slots.mapIndexed { j, s -> if (j == i) change(s) else s }) }

    private fun species(s: TeamSlot) = s.speciesId?.let(data.speciesById::get)

    override fun onRename(name: String) = edit("name") { it.copy(name = name) }

    override fun onNote(text: String) = edit("note") { it.copy(note = text.take(NOTE_MAX_CHARS)) }

    override fun onApplySlot(slot: Int, value: TeamSlot) {
        if (value.speciesId != null && value.speciesId !in rosterIds) return
        editSlot(slot) { now ->
            val next = value.copy(moves = List(MOVES_PER_SLOT) { value.moves.getOrNull(it) })
            // Locks belong to the Pokémon they were set on: another one starts without any.
            if (next.speciesId == now.speciesId) next else next.copy(keep = emptySet(), locks = SlotLocks.NONE)
        }
    }

    override fun onReplaceTeam(team: Team) = edit { team.copy(id = teamId) }

    override fun onSwap(a: Int, b: Int) = edit { it.withSlotsSwapped(a, b) }

    override fun onPutBack(slot: Int, removed: TeamSlot): String? {
        val slots = (_state.value as? TeamEditorScreenState.Ready)?.ui?.team?.slots ?: return TEAM_FULL
        if (removed in slots) return null // the bar's Undo was quicker
        val num = removed.speciesId?.let(data.speciesById::get)?.num
        data.speciesById[removed.speciesId]?.takeIf { num != null && slots.any { s -> s.speciesId?.let(data.speciesById::get)?.num == num } }?.let { return "${it.name} is already on the team." }
        val at = slot.takeIf { slots.getOrNull(it)?.speciesId == null } ?: slots.indexOfFirst { it.speciesId == null }
        if (at < 0) return TEAM_FULL
        editSlot(at) { removed }
        return null
    }

    override fun onUndo() { undo.undo()?.let { t -> edit(record = false) { t } } }

    override fun onRedo() { undo.redo()?.let { t -> edit(record = false) { t } } }

    override fun onSpecies(slot: Int, id: String) {
        val species = data.speciesById[id]?.takeIf { it.id in rosterIds } ?: return
        // The first ability is often the rare one: with a choice to make, the player makes it (Left to do lists it).
        editSlot(slot) { slotWithSpecies(it, species).copy(ability = abilityIds(species).singleOrNull()) }
    }

    override fun onClearSlot(slot: Int) = editSlot(slot) { TeamSlot() }

    override fun onAbility(slot: Int, id: String) = editSlot(slot) { s ->
        if (species(s)?.let { id in abilityIds(it) } == true) s.copy(ability = id) else s
    }

    override fun onItem(slot: Int, id: String?) {
        if (id != null && id !in data.itemsById) return
        editSlot(slot) { it.copy(item = id) }
    }

    override fun onShiny(slot: Int, on: Boolean) = editSlot(slot) { if (it.speciesId == null) it else it.copy(shiny = on) }

    override fun onNature(slot: Int, nature: Nature) = editSlot(slot) { it.copy(nature = nature) }

    override fun onSp(slot: Int, stat: Stat, value: Int) =
        editSlot(slot, "sp:$slot:${stat.name}") { it.copy(sp = withSp(it.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onMove(slot: Int, index: Int, id: String?) = editSlot(slot) { s ->
        // A move fits one place only: one already in another place leaves the slot as it is (the same place, or clearing, is fine).
        if (id != null && s.moves.withIndex().any { (i, m) -> i != index && m == id }) s
        else if (id == null || species(s)?.learnset?.contains(id) == true) slotWithMove(s, index, id).copy(keep = keepAfterMove(s.keep, index, id)) else s
    }

    override fun onMoveOrder(slot: Int, from: Int, to: Int) = editSlot(slot) { s -> slotWithMovesReordered(s, from, to) }

    override fun onKeep(slot: Int, place: Int, on: Boolean) = editSlot(slot) { s ->
        when {
            !on -> s.copy(keep = s.keep - place)
            s.moves.getOrNull(place) != null -> s.copy(keep = s.keep + place)
            else -> s // an empty place has nothing to keep
        }
    }
}
