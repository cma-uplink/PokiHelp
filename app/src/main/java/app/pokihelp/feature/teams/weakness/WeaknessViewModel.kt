package app.pokihelp.feature.teams.weakness

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * The weakness drill-down for one team. The team is the saver's unsaved copy when there is one, else the stored one (as
 * the editor loads it). A fix goes through [applyEdit] (TeamEditBus), whose pending copy flows back in, so the analysis
 * re-runs by itself; a newer team or type cancels an older run.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WeaknessViewModel(
    private val data: GameData,
    teams: Flow<TeamsState>,
    pending: Flow<Map<String, Team>>,
    brains: Flow<TeamBrain>,
    private val teamId: String,
    private val routeType: String,
    private val applyEdit: (Team) -> Unit,
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val canonical = knownTypes(listOf(routeType)).firstOrNull()
    private val type = MutableStateFlow(canonical)

    /** The newest copy of the team (null: gone) and whether the store failed. */
    private val team: StateFlow<Pair<Team?, Boolean>?> = combine(teams, pending) { s, p -> s.teams.firstOrNull { it.id == teamId }?.let { p[teamId] ?: it } to s.error }
        .distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<WeaknessUi> = combine(team, brains, type) { t, b, ty -> Triple(t, b, ty) }
        .mapLatest { (t, brain, ty) ->
            if (t == null) return@mapLatest WeaknessUi.Loading
            weaknessProblem(t.first, t.second, ty) ?: try {
                withContext(work) {
                    val src = brain.context.threatSource()
                    val detail = brain.weakness(t.first!!.slots, ty!!) { ensureActive() }
                    WeaknessUi.Ready(t.first!!, detail, chipTypes(detail, canonical!!, ty), brain.context.metaTeams.isNotEmpty() || src.slots.isNotEmpty(), src)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                WeaknessUi.Problem("Analysis unavailable", UNAVAILABLE) // spec 8.6: a brain failure never breaks the screen
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeaknessUi.Loading)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    fun onType(t: String) { type.value = knownTypes(listOf(t)).firstOrNull() ?: return }

    /** Applies [fix] to the newest copy of the team; a fix that no longer fits does nothing. */
    fun apply(fix: Fix) {
        val now = team.value?.first ?: return
        val done = applyFix(data, now, fix) ?: return
        applyEdit(done.team)
        _messages.tryEmit(done.message)
    }
}
