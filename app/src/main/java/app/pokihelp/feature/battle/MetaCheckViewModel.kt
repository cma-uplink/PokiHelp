package app.pokihelp.feature.battle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
)

const val TEAM_NOT_FOUND = "Team not found"
const val NO_SAMPLES = "No sample teams to check."

/** [hasTeams]: there is something to check against (the sample or tournament teams). */
fun metaCheckState(team: Team?, brain: TeamBrain, hasTeams: Boolean = brain.context.metaTeams.isNotEmpty(), check: (Team) -> List<MetaMatchup>): MetaCheckUiState {
    val doubles = brain.context.doubles
    fun says(m: String) = MetaCheckUiState(team, m, emptyList(), "")
    return when {
        team == null -> says(TEAM_NOT_FOUND)
        !hasTeams -> says(NO_SAMPLES)
        filledCount(team.slots) < pickCount(doubles) -> says(tooFewMessage(doubles))
        else -> check(team).let { MetaCheckUiState(team, null, sortedMatchups(it), metaSummary(it)) }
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
) : ViewModel() {
    val state: StateFlow<MetaCheckUiState?> = combine(teams, brains, tournaments) { ts, b, f -> Triple(ts.firstOrNull { it.id == teamId }, b, f) }
        .distinctUntilChanged() // another team's edit changes nothing here
        .mapLatest { (team, brain, file) ->
            try {
                withContext(work) {
                    val tops = teamsToCheck(file, brain)
                    val keys = tops.withIndex().mapNotNull { (i, t) -> t.foeKey?.let { i to it } }.toMap()
                    metaCheckState(team, brain, hasTeams = tops.isNotEmpty()) { t ->
                        topMatchups(brain.context.data, brain, sixSlots(t.slots), tops) { ensureActive() }
                    }.copy(foeKeys = keys, tournament = keys.isNotEmpty())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MetaCheckUiState(team, UNAVAILABLE, emptyList(), "") // spec 8.6
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
