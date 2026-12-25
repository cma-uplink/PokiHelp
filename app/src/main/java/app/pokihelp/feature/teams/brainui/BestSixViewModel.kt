package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.TeamBrain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface BestSixState {
    data object Idle : BestSixState
    data class Running(val progress: Float) : BestSixState
    data class Done(val team: BestTeam) : BestSixState
    data object Failed : BestSixState
}

const val BEST_SIX_NAME = "Best 6"

/** Best 6 (spec 8.5): one search at a time on [dispatcher], cancellable; the result can be saved as a new team. */
class BestSixViewModel(
    brains: Flow<TeamBrain>,
    owned: Flow<CollectionState>,
    private val store: TeamsStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private val brain = brains.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Owned species count; null until the collection is read. */
    val ownedCount: StateFlow<Int?> = owned.map { it.ids.size }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _state = MutableStateFlow<BestSixState>(BestSixState.Idle)
    val state: StateFlow<BestSixState> = _state.asStateFlow()

    private val _ownedOnly = MutableStateFlow(true)
    val ownedOnly: StateFlow<Boolean> = _ownedOnly.asStateFlow()
    fun setOwnedOnly(on: Boolean) { _ownedOnly.value = on }

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    /** The team the last result was saved as, so the bar offers Open team instead of a second Save; null until saved. */
    private val _savedId = MutableStateFlow<String?>(null)
    val savedId: StateFlow<String?> = _savedId.asStateFlow()

    /** The options of the last build, so "Try again without…" and "Keep and rebuild" add to them. */
    private var last = BestSixOptions()
    private var job: Job? = null
    private var saving = false

    fun build() = run(BestSixOptions(ownedOnly = _ownedOnly.value))

    fun rebuildWithout(ids: Set<String>) = run(last.copy(ownedOnly = _ownedOnly.value, exclude = last.exclude + ids, mustInclude = last.mustInclude - ids))

    fun rebuildKeeping(ids: Set<String>) = run(last.copy(ownedOnly = _ownedOnly.value, mustInclude = ids, exclude = last.exclude - ids))

    private fun run(options: BestSixOptions) {
        job?.cancel()
        last = options
        _saveFailed.value = false
        _savedId.value = null
        _state.value = BestSixState.Running(0f)
        job = viewModelScope.launch {
            val b = brain.filterNotNull().first()
            _state.value = try {
                BestSixState.Done(withContext(dispatcher) {
                    b.bestSix(options, { ensureActive() }) { p -> _state.update { if (it is BestSixState.Running) BestSixState.Running(p) else it } }
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                BestSixState.Failed
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.value = BestSixState.Idle
    }

    /** Adds the result as a new team named "Best 6" at the top of the list, then hands its id back to open it. */
    fun save(onSaved: (String) -> Unit) {
        val best = (_state.value as? BestSixState.Done)?.team ?: return
        if (saving) return
        _savedId.value?.let { return onSaved(it) } // saved already: open that team, never a copy
        saving = true
        val team = Team(newId(), BEST_SIX_NAME, (best.slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE))
        viewModelScope.launch {
            val ok = try { store.update { listOf(team) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            saving = false
            _saveFailed.value = !ok
            if (ok) { _savedId.value = team.id; onSaved(team.id) }
        }
    }
}
