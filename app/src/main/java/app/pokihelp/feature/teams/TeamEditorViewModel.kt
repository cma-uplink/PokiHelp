package app.pokihelp.feature.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.NoTeamHistory
import app.pokihelp.core.data.TeamHistoryRecorder
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.history.TeamUndo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SlotView(
    val slot: TeamSlot,
    val species: Species?,
    val stats: Stats?,
    val itemName: String?,
    val moves: List<Move?>,
    val abilities: List<Ability> = emptyList(),
    val learnable: List<Move> = emptyList(),
)

data class TeamEditorUiState(
    val team: Team,
    val slots: List<SlotView>,
    val warnings: List<TeamWarning>,
    val defense: List<TypeCoverage>,
    val roster: List<Species>,
    val items: List<Item>,
    val level: Int,
    val maxSpPerStat: Int,
    val maxSpTotal: Int,
    val offense: List<OffenseCoverage> = emptyList(),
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
    team: Team, data: GameData, roster: List<Species> = teamRoster(data), rosterIds: Set<String> = roster.mapTo(HashSet()) { it.id },
    items: List<Item> = data.items.sortedBy { it.name },
): TeamEditorUiState {
    val slots = team.slots.map { s ->
        val species = s.speciesId?.let(data.speciesById::get)
        SlotView(
            slot = s,
            species = species,
            stats = slotStats(data, s),
            itemName = s.item?.let { data.itemsById[it]?.name ?: it },
            moves = s.moves.map { m -> m?.let(data.movesById::get) },
            abilities = species?.let { abilityIds(it).map { id -> data.abilitiesById[id] ?: Ability(id, id, "") } }.orEmpty(),
            learnable = species?.let { learnableMoves(data, it) }.orEmpty(),
        )
    }
    return TeamEditorUiState(
        team = team,
        slots = slots,
        warnings = validateTeam(team, data, rosterIds),
        defense = teamDefense(data.typeChart, teamDefenders(data, team.slots)),
        roster = roster,
        items = items,
        level = data.rules.level,
        maxSpPerStat = data.rules.maxSpPerStat,
        maxSpTotal = data.rules.maxSpTotal,
        offense = teamOffense(data, team.slots),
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
    fun onNature(slot: Int, nature: Nature) {}
    fun onSp(slot: Int, stat: Stat, value: Int) {}
    fun onMove(slot: Int, index: Int, id: String?) {}
    fun onNote(text: String) {}
    /** Replaces slot [slot] whole, e.g. with an owned build or a suggestion; nothing of the old slot is kept. */
    fun onApplySlot(slot: Int, value: TeamSlot) {}
    /** Replaces the whole team (a fix or a restored version); the editor's own team id is kept. */
    fun onReplaceTeam(team: Team) {}
    fun onUndo() {}
    fun onRedo() {}
}

/**
 * Edits one team in memory so sliders and typing stay instant, and hands every change to the app-wide [TeamSaver],
 * which writes the newest copy, retries failures and keeps unsaved edits for the next editor that opens this team.
 */
private const val THREAT_DEBOUNCE_MS = 150L

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TeamEditorViewModel(
    private val data: GameData,
    private val store: TeamsStore,
    private val saver: TeamSaver,
    private val teamId: String,
    private val threatIds: List<String> = emptyList(),
    format: Flow<BattleFormat> = flowOf(BattleFormat.DOUBLES),
    private val history: TeamHistoryRecorder = NoTeamHistory,
    edits: Flow<Team> = emptyFlow(), // TeamEditBus.edits: changes made on other screens
    private val threatIdsFor: (doubles: Boolean) -> List<String> = { threatIds }, // pro tools: real usage order per format
    threatRefresh: Flow<Any?> = flowOf(Unit), // each emission (a new usage file) re-reads threatIdsFor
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

    /** False when the data has none of the threat ids: the report then hides the card rather than load forever. */
    val hasThreats: Boolean = (threatIdsFor(true) + threatIdsFor(false)).any { it in data.speciesById }

    /**
     * Meta threats for the report, null until the first result. Recomputed on a background thread once edits settle (a slider drag
     * is one run, not one per tick) and on a Doubles/Singles change; a newer team cancels an older run between members.
     */
    val threats: StateFlow<List<ThreatSummary>?> = combine(
        _state.map { (it as? TeamEditorScreenState.Ready)?.ui?.team?.slots }.filterNotNull().distinctUntilChanged().debounce(THREAT_DEBOUNCE_MS),
        format.catch { emit(BattleFormat.DOUBLES) },
        threatRefresh.catch { emit(Unit) },
    ) { slots, f, _ -> slots to (f == BattleFormat.DOUBLES) }
        .mapLatest { (slots, doubles) -> withContext(work) { threatSummaries(data, slots, threatIdsFor(doubles), doubles) { ensureActive() } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val items = data.items.sortedBy { it.name }
    val saveFailed: StateFlow<Boolean> = saver.failing.map { teamId in it }.stateIn(viewModelScope, SharingStarted.Eagerly, teamId in saver.failing.value)

    init {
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
        if (name != now.name.trim()) _state.value = TeamEditorScreenState.Ready(build(now.copy(name = name)))
    }

    private fun build(team: Team) = buildEditorState(team, data, roster, rosterIds, items)

    /** [key] lets undo merge a run of edits to one thing (`sp:<slot>:<stat>`, `name`, `note`); [record] is false for undo/redo. */
    private fun edit(key: String? = null, record: Boolean = true, change: (Team) -> Team) {
        val now = (_state.value as? TeamEditorScreenState.Ready)?.ui?.team ?: return
        val next = change(now)
        if (next == now) return
        _state.value = TeamEditorScreenState.Ready(build(next))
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
        editSlot(slot) { value.copy(moves = List(MOVES_PER_SLOT) { value.moves.getOrNull(it) }) }
    }

    override fun onReplaceTeam(team: Team) = edit { team.copy(id = teamId) }

    override fun onUndo() { undo.undo()?.let { t -> edit(record = false) { t } } }

    override fun onRedo() { undo.redo()?.let { t -> edit(record = false) { t } } }

    override fun onSpecies(slot: Int, id: String) {
        val species = data.speciesById[id]?.takeIf { it.id in rosterIds } ?: return
        editSlot(slot) { slotWithSpecies(it, species) }
    }

    override fun onClearSlot(slot: Int) = editSlot(slot) { TeamSlot() }

    override fun onAbility(slot: Int, id: String) = editSlot(slot) { s ->
        if (species(s)?.let { id in abilityIds(it) } == true) s.copy(ability = id) else s
    }

    override fun onItem(slot: Int, id: String?) {
        if (id != null && id !in data.itemsById) return
        editSlot(slot) { it.copy(item = id) }
    }

    override fun onNature(slot: Int, nature: Nature) = editSlot(slot) { it.copy(nature = nature) }

    override fun onSp(slot: Int, stat: Stat, value: Int) =
        editSlot(slot, "sp:$slot:${stat.name}") { it.copy(sp = withSp(it.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onMove(slot: Int, index: Int, id: String?) = editSlot(slot) { s ->
        if (id == null || species(s)?.learnset?.contains(id) == true) slotWithMove(s, index, id) else s
    }
}
