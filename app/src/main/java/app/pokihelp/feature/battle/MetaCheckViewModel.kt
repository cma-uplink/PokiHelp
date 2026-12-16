package app.pokihelp.feature.battle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.Team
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
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/** [matchups] sorted Bad, Even, Good; empty while [message] explains why. [team] null: the team was deleted. */
data class MetaCheckUiState(val team: Team?, val message: String?, val matchups: List<MetaMatchup>, val summary: String)

const val TEAM_NOT_FOUND = "Team not found"
const val NO_SAMPLES = "No sample teams to check."

fun metaCheckState(team: Team?, brain: TeamBrain, check: (Team) -> List<MetaMatchup>): MetaCheckUiState {
    val doubles = brain.context.doubles
    fun says(m: String) = MetaCheckUiState(team, m, emptyList(), "")
    return when {
        team == null -> says(TEAM_NOT_FOUND)
        brain.context.metaTeams.isEmpty() -> says(NO_SAMPLES)
        filledCount(team.slots) < pickCount(doubles) -> says(tooFewMessage(doubles))
        else -> check(team).let { MetaCheckUiState(team, null, sortedMatchups(it), metaSummary(it)) }
    }
}

/** Meta check (spec 9.3): one bring plan per sample team, recomputed when the team or the brain (format) changes. */
@OptIn(ExperimentalCoroutinesApi::class)
class MetaCheckViewModel(teams: Flow<List<Team>>, brains: Flow<TeamBrain>, teamId: String, private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default) : ViewModel() {
    val state: StateFlow<MetaCheckUiState?> = combine(teams, brains) { ts, b -> ts.firstOrNull { it.id == teamId } to b }
        .distinctUntilChanged() // another team's edit changes nothing here
        .mapLatest { (team, brain) ->
            try {
                withContext(work) { metaCheckState(team, brain) { t -> brain.metaCheck(sixSlots(t.slots)) { ensureActive() } } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                MetaCheckUiState(team, UNAVAILABLE, emptyList(), "") // spec 8.6
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
