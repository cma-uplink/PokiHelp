package app.pokihelp.feature.battle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive

private const val A = "a"
private const val B = "b"

const val COMPARE_NEEDS_TWO = "Make a second team to compare with."

/** [a] and [b] are null while [message] says why (fewer than two teams, or the brain failed). [teams] is empty with no teams at all. */
data class CompareUiState(val teams: List<Team>, val aId: String?, val bId: String?, val a: CompareSide?, val b: CompareSide?, val message: String?)

/** Compare two teams (wave 2, item 4). [aId] from the route (the team page's or Teams list's team); [bId] defaults to another team. */
@OptIn(ExperimentalCoroutinesApi::class)
class CompareTeamsViewModel(
    teams: Flow<List<Team>>, brains: Flow<TeamBrain>, aId: String?, bId: String?,
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    /** Keeps the two choices over process death. */
    private val saved: SavedStateHandle = SavedStateHandle(),
    /** The game data [brains] is made from; a data update changes it here and keeps the choices. */
    private val game: MutableStateFlow<GameData>? = null,
) : ViewModel() {
    private val chosenA = MutableStateFlow(saved[A] ?: aId)
    private val chosenB = MutableStateFlow(saved[B] ?: bId)

    fun onData(data: GameData) { game?.value = data }

    private fun choose(a: String?, b: String?) {
        chosenA.value = a
        chosenB.value = b
        saved[A] = a
        saved[B] = b
    }

    val state: StateFlow<CompareUiState?> = combine(chosenA, chosenB, teams, brains) { a, b, ts, brain -> Inputs(a, b, ts, brain) }
        .mapLatest { (a, b, ts, brain) ->
            val ta = ts.firstOrNull { it.id == a } ?: ts.firstOrNull()
            val tb = ts.firstOrNull { it.id == b && it.id != ta?.id } ?: otherTeam(ts, ta?.id)?.let { id -> ts.firstOrNull { it.id == id } }
            val base = CompareUiState(ts, ta?.id, tb?.id, null, null, null)
            when {
                ta == null -> base
                tb == null || tb.id == ta.id -> base.copy(message = COMPARE_NEEDS_TWO)
                else -> try {
                    withContext(work) { val data = brain.context.data; base.copy(a = compareSide(data, brain, ta) { ensureActive() }, b = compareSide(data, brain, tb) { ensureActive() }) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    base.copy(message = UNAVAILABLE)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private data class Inputs(val a: String?, val b: String?, val teams: List<Team>, val brain: TeamBrain)

    fun onA(id: String) {
        // Choosing B's team for A swaps them, so the two sides never match.
        choose(id, if (id == state.value?.bId) state.value?.aId else chosenB.value)
    }

    fun onB(id: String) {
        choose(if (id == state.value?.aId) state.value?.bId else chosenA.value, id)
    }

    fun onSwap() {
        val s = state.value ?: return
        choose(s.bId, s.aId)
    }
}
