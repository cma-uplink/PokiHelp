package app.pokihelp.feature.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.withSp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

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
        defense = teamDefense(data.typeChart, slots.mapNotNull { it.species?.types }),
        roster = roster,
        items = items,
        level = data.rules.level,
        maxSpPerStat = data.rules.maxSpPerStat,
        maxSpTotal = data.rules.maxSpTotal,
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
}

/**
 * Edits one team in memory so sliders and typing stay instant. Changes go to the store through a conflated queue with
 * one writer on [saveScope] (the app scope): writes stay in order, a slider drag costs a few writes, and leaving the
 * screen still saves the last edit (the queue is closed, then drained). A failed save is retried with backoff, newest
 * edit first, until it succeeds; [saveFailed] is true meanwhile so the screen can say so.
 */
class TeamEditorViewModel(
    private val data: GameData,
    private val store: TeamsStore,
    private val teamId: String,
    private val saveScope: CoroutineScope,
    private val retryDelayMs: (attempt: Int) -> Long = { minOf(5_000L, 500L shl it) },
) : ViewModel(), TeamEditorActions {
    private val roster = teamRoster(data)
    private val rosterIds = roster.mapTo(HashSet()) { it.id }
    private val _state = MutableStateFlow<TeamEditorScreenState>(TeamEditorScreenState.Loading)
    val state: StateFlow<TeamEditorScreenState> = _state.asStateFlow()
    private val items = data.items.sortedBy { it.name }
    private val saves = Channel<Team>(Channel.CONFLATED)
    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    init {
        saveScope.launch {
            for (first in saves) {
                var team = first
                var attempt = 0
                while (!save(team)) {
                    _saveFailed.value = true
                    delay(retryDelayMs(attempt++))
                    saves.tryReceive().getOrNull()?.let { team = it } // a newer edit replaces the one that failed
                }
                _saveFailed.value = false
            }
        }
        viewModelScope.launch {
            val s = store.teams.first()
            val team = s.teams.firstOrNull { it.id == teamId }
            _state.value = when {
                team != null -> TeamEditorScreenState.Ready(build(team))
                s.error -> TeamEditorScreenState.Unreadable
                else -> TeamEditorScreenState.Missing
            }
        }
    }

    /** Never throws (but cancellation), so one bad write can't end the save loop. The name is trimmed only here, so typing a space still works. */
    private suspend fun save(team: Team): Boolean = try {
        val stored = team.copy(name = team.name.trim())
        store.update { list -> list.map { if (it.id == stored.id) stored else it } }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    private fun build(team: Team) = buildEditorState(team, data, roster, rosterIds, items)

    private fun edit(change: (Team) -> Team) {
        val now = (_state.value as? TeamEditorScreenState.Ready)?.ui?.team ?: return
        val next = change(now)
        if (next == now) return
        _state.value = TeamEditorScreenState.Ready(build(next))
        saves.trySend(next)
    }

    override fun onCleared() { saves.close() }

    private fun editSlot(i: Int, change: (TeamSlot) -> TeamSlot) =
        edit { t -> if (i !in t.slots.indices) t else t.copy(slots = t.slots.mapIndexed { j, s -> if (j == i) change(s) else s }) }

    private fun species(s: TeamSlot) = s.speciesId?.let(data.speciesById::get)

    override fun onRename(name: String) = edit { it.copy(name = name) }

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
        editSlot(slot) { it.copy(sp = withSp(it.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)) }

    override fun onMove(slot: Int, index: Int, id: String?) = editSlot(slot) { s ->
        if (id == null || species(s)?.learnset?.contains(id) == true) slotWithMove(s, index, id) else s
    }
}
