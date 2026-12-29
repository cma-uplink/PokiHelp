package app.pokihelp.feature.battle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * [matchups] sorted Bad, Even, Good (worst first within each); empty while [message] explains why. [team] null: the team was
 * deleted. [foeKeys]: a tournament matchup's planner key by its [MetaMatchup.index]; a sample one has none and opens by index.
 * [tournament]: the matchups are the top tournament teams ([TOP_TEAMS]), not the sample teams.
 */
data class MetaCheckUiState(
    val team: Team?, val message: String?, val matchups: List<MetaMatchup>, val summary: String,
    val foeKeys: Map<Int, String> = emptyMap(), val tournament: Boolean = false,
    /** Every saved team, for the choice at the top. */
    val teams: List<Team> = emptyList(),
    /** The foes of the top teams at most one of yours beats ([sureAnswers]), the most pressing first. */
    val sure: List<SureAnswer> = emptyList(),
    /** Where the tournament teams come from and when, with its link; null for the sample teams. */
    val credit: MetaCredit? = null,
    /** The team was just chosen: its check is still running and nothing below is about it yet. */
    val checking: Boolean = false,
)

data class MetaCredit(val label: String, val generatedAt: String, val url: String)

const val TEAM_NOT_FOUND = "Team not found"
private const val TEAM = "team"
const val NO_SAMPLES = "No sample teams to check."

/** [hasTeams]: there is something to check against (the sample or tournament teams). */
fun metaCheckState(team: Team?, brain: TeamBrain, hasTeams: Boolean = brain.context.metaTeams.isNotEmpty(), check: (Team) -> List<MetaMatchup>): MetaCheckUiState {
    val doubles = brain.context.doubles
    fun says(m: String) = MetaCheckUiState(team, m, emptyList(), "")
    return when {
        team == null -> says(TEAM_NOT_FOUND)
        !hasTeams -> says(NO_SAMPLES)
        filledCount(team.slots) < pickCount(doubles) -> says(tooFewMessage(doubles))
        else -> check(team).let { MetaCheckUiState(team, null, sortedMatchups(it), metaCounts(it)) }
    }
}

/**
 * The teams to check against: the top [TOP_TEAMS] tournament teams when the file has them, else the brain's meta teams (the
 * sample teams), which the planner opens by index.
 */
fun teamsToCheck(file: TournamentFile?, brain: TeamBrain): List<TopTeam> =
    topTournamentTeams(file, brain.context.data).ifEmpty { brain.context.metaTeams.map { TopTeam(it, null) } }

/**
 * Meta check (spec 9.3; wave 2 item 2): one bring plan per top tournament team (or sample team), with its lead, back and battle
 * notes, recomputed when the team, the brain (format) or the tournament file changes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MetaCheckViewModel(
    teams: Flow<List<Team>>, brains: Flow<TeamBrain>, teamId: String,
    /** The tournament file (null while loading or missing: the sample teams are checked). */
    tournaments: Flow<TournamentFile?> = flowOf(null),
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    private val saved: SavedStateHandle = SavedStateHandle(),
    /** The game data [brains] is made from; a data update changes it here and keeps the chosen team. */
    private val game: MutableStateFlow<GameData>? = null,
) : ViewModel() {
    private val chosen = MutableStateFlow(saved[TEAM] ?: teamId)

    fun onData(data: GameData) { game?.value = data }

    fun onTeam(id: String) { chosen.value = id; saved[TEAM] = id }

    private val checked = combine(chosen, teams, brains, tournaments) { id, ts, b, f -> Triple(ts.firstOrNull { it.id == id }, b, f) }
        .distinctUntilChanged() // another team's edit changes nothing here
        .mapLatest { (team, brain, file) ->
            try {
                withContext(work) {
                    val tops = teamsToCheck(file, brain)
                    val keys = tops.withIndex().mapNotNull { (i, t) -> t.foeKey?.let { i to it } }.toMap()
                    metaCheckState(team, brain, hasTeams = tops.isNotEmpty()) { t ->
                        topMatchups(brain.context.data, brain, sixSlots(t.slots), tops) { ensureActive() }
                    }.let {
                        it.copy(
                            foeKeys = keys, tournament = keys.isNotEmpty(), sure = sureAnswers(brain.context.data, it.matchups),
                            credit = file?.takeIf { keys.isNotEmpty() }?.let { f -> MetaCredit(f.label, f.generatedAt, f.sourceUrl) },
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MetaCheckUiState(team, UNAVAILABLE, emptyList(), "") // spec 8.6
            }
        }

    // Another team chosen shows at once, without the results of the one before.
    val state: StateFlow<MetaCheckUiState?> = combine(checked, teams, chosen) { s, ts, id ->
        val want = ts.firstOrNull { it.id == id }
        if (want != null && s.team?.id != id) MetaCheckUiState(want, null, emptyList(), "", teams = ts, checking = true) else s.copy(teams = ts)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
