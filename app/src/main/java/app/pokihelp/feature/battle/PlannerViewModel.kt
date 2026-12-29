package app.pokihelp.feature.battle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.teamRoster
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * [opponents] is always six slots, empty ones included. [plan] is null while [message] says why (too few members, no
 * opponent yet); both are null when there are no teams. [opponentIndex]: the [opponents] index of each plan answer's opponent.
 */
data class PlannerUiState(
    val teams: List<Team>,
    val team: Team?,
    val opponents: List<TeamSlot>,
    val metaTeams: List<MetaTeam>,
    val doubles: Boolean,
    val message: String?,
    val plan: BringPlan?,
    val opponentIndex: List<Int> = emptyList(),
    /** The tournament team the route loaded ("1st · <Event>") while their team is still exactly it; else null. */
    val foeName: String? = null,
    /** Battle notes for the plan's bring against their team (priority blockers, Trick Room, weather, Intimidate); wave 2. */
    val notes: List<Reason> = emptyList(),
    /** Another team was just chosen: its plan is still being made. */
    val planning: Boolean = false,
) {
    /** The sample team the opponents match exactly, for the chip's selected state. */
    val loadedSample: Int get() = metaTeams.indexOfFirst { sixSlots(it.slots) == opponents }
}

/** Saved teams with the editor's unsaved copies on top, so a plan opened from the editor sees its latest edits. */
fun savedTeams(store: Flow<TeamsState>, pending: Flow<Map<String, Team>>): Flow<List<Team>> =
    combine(store, pending) { s, p -> s.teams.map { p[it.id] ?: it } }

const val PICK_THEIRS = "Add their team to see a plan"

private const val TEAM = "team"
private const val THEIRS = "theirs"
private val SLOTS = Json { ignoreUnknownKeys = true; coerceInputValues = true }

interface PlannerActions {
    fun onTeam(id: String) {}
    fun onOpponent(index: Int, speciesId: String) {}
    fun onClearOpponent(index: Int) {}
    fun onClearAll() {}
    fun onRestoreOpponents(before: List<TeamSlot>) {}
    fun onLoadSample(index: Int) {}
    /** Their team from copied text ([theirTeamFromText]); nothing changes when it is empty. */
    fun onPaste(slots: List<TeamSlot>) {}
}

/** Bring-4 planner (spec 9.2). A new brain (format or owned list changed) recomputes; a newer choice cancels an older run. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlannerViewModel(
    /** The game data in use; a data update changes it here ([onData]) and keeps what was entered. */
    private val game: MutableStateFlow<GameData>, teams: Flow<List<Team>>, private val brains: Flow<TeamBrain>, teamId: String?, metaIndex: Int?,
    /** A tournament team from the route (Meta, Teams: "Plan against this team"); null when there is none or it is gone. */
    loadFoe: suspend () -> MetaTeam? = { null },
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    /** Keeps the chosen team and their six over process death. */
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel(), PlannerActions {
    private val data: GameData get() = game.value
    val roster: List<Species> get() = teamRoster(data)
    private val chosen = MutableStateFlow(saved[TEAM] ?: teamId)
    private val entered: List<TeamSlot>? = saved.get<String>(THEIRS)?.let { text -> runCatching { SLOTS.decodeFromString<List<TeamSlot>>(text) }.getOrNull() }
    private val opponents = MutableStateFlow(entered?.let { sixSlots(it).map { s -> knownSlot(data, s) } } ?: EMPTY_SIX)
    private val foe = MutableStateFlow<MetaTeam?>(null)

    init {
        // Their team from the route, as the sample preset below; a pick made meanwhile wins.
        viewModelScope.launch {
            loadFoe()?.let { t -> foe.value = t; if (entered == null) opponents.compareAndSet(EMPTY_SIX, sixSlots(t.slots)) }
        }
        // The sample preset from the route; an out-of-range index loads nothing. A pick made meanwhile wins.
        if (metaIndex != null && entered == null) viewModelScope.launch {
            samplePreset(brains.first().context.metaTeams, metaIndex)?.let { opponents.compareAndSet(EMPTY_SIX, it) }
        }
        // Skips the start value: only what was loaded or entered is kept.
        viewModelScope.launch { opponents.drop(1).collect { saved[THEIRS] = SLOTS.encodeToString(it) } }
    }

    private var shownTeam: String? = null

    val state: StateFlow<PlannerUiState?> = combine(chosen, opponents, teams, brains, foe) { id, opp, ts, brain, f -> Inputs(id, opp, ts, brain, f) }
        .transformLatest { (id, opp, ts, brain, f) ->
            val data = brain.context.data
            val team = ts.firstOrNull { it.id == id } ?: ts.firstOrNull()
            val doubles = brain.context.doubles
            val foeName = f?.takeIf { sixSlots(it.slots) == opp }?.name
            val base = PlannerUiState(ts, team, opp, brain.context.metaTeams, doubles, null, null, foeName = foeName)
            // Another team shows at once, without the plan of the one before.
            val before = shownTeam
            shownTeam = team?.id
            emit(when {
                team == null -> base
                filledCount(team.slots) < pickCount(doubles) -> base.copy(message = tooFewMessage(doubles))
                opp.none { it.speciesId != null } -> base.copy(message = PICK_THEIRS)
                else -> {
                    val index = opp.indices.filter { opp[it].speciesId != null }
                    if (before != null && before != team.id) emit(base.copy(planning = true))
                    try {
                        val (plan, notes) = withContext(work) {
                            val mine = sixSlots(team.slots)
                            val theirs = index.map(opp::get)
                            val plan = brain.bringFour(mine, theirs) { ensureActive() }
                            plan to planNotes(data, brain, mine, plan, theirs)
                        }
                        base.copy(plan = plan, opponentIndex = index, notes = notes)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        base.copy(message = UNAVAILABLE) // spec 8.6
                    }
                }
            })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private data class Inputs(val id: String?, val opp: List<TeamSlot>, val teams: List<Team>, val brain: TeamBrain, val foe: MetaTeam?)

    override fun onTeam(id: String) { chosen.value = id; saved[TEAM] = id }

    /** New game data: the brain follows it, and their team loses only what the data no longer has. */
    fun onData(data: GameData) {
        if (data === game.value) return
        opponents.update { six -> six.map { knownSlot(data, it) } }
        game.value = data
    }

    override fun onOpponent(index: Int, speciesId: String) {
        val sp = data.speciesById[speciesId] ?: return
        opponents.value = opponents.value.toMutableList().also { it[index] = slotWithSpecies(TeamSlot(), sp) }
    }

    override fun onClearOpponent(index: Int) { opponents.value = opponents.value.toMutableList().also { it[index] = TeamSlot() } }
    override fun onClearAll() { opponents.value = EMPTY_SIX }
    override fun onRestoreOpponents(before: List<TeamSlot>) { opponents.value = restoredOpponents(opponents.value, before) }

    override fun onPaste(slots: List<TeamSlot>) { if (slots.isNotEmpty()) opponents.value = sixSlots(slots) }

    override fun onLoadSample(index: Int) {
        viewModelScope.launch { samplePreset(brains.first().context.metaTeams, index)?.let { opponents.value = it } }
    }
}
