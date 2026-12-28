package app.pokihelp.feature.teams.brainui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.domain.brain.BuildAdvice
import app.pokihelp.core.domain.brain.GapFill
import app.pokihelp.core.domain.brain.ItemAdvice
import app.pokihelp.core.domain.brain.PopularSet
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext

/**
 * The team brain for one open team (spec 8), shared by H6-H9. Edits arrive through [setSlots]; a burst of them is one run
 * (debounce), and a newer team cancels the run for the older one (mapLatest). Brain work runs on [dispatcher].
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class EditorBrainViewModel(
    /** The brain the results come from, for work a tap starts ("Why not this one?"). */
    val brains: Flow<TeamBrain>,
    debounceMs: Long = 250,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val slots = MutableStateFlow<List<TeamSlot>?>(null)

    fun setSlots(value: List<TeamSlot>) { slots.value = value }

    private val inputs = combine(brains, slots.filterNotNull().debounce(debounceMs)) { b, s -> b to s }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private fun <T> results(run: CoroutineScope.(TeamBrain, List<TeamSlot>) -> T): Flow<Load<T>> =
        inputs.mapLatest { (brain, team) -> load { run(brain, team) } }

    /** Any failure but cancellation becomes [Load.Failed]: the card says so and the editor keeps working (spec 8.6). */
    private suspend fun <T> load(block: CoroutineScope.() -> T): Load<T> = try {
        Load.Ready(withContext(dispatcher) { block() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Load.Failed
    }

    fun tips(index: Int): Flow<Load<BuildAdvice>> = results { b, s -> b.buildFor(s, index, s[index].keep) }

    /** "Rebuild from scratch": the whole proposal on the fixed scorer, around the kept places. */
    fun rebuild(index: Int): Flow<Load<BuildAdvice>> = results { b, s -> b.rebuildFor(s, index, s[index].keep) }

    /** The brain's format: tournament sets show in Doubles only. */
    fun doubles(): Flow<Boolean> = inputs.map { (brain, _) -> brain.context.doubles }.distinctUntilChanged()

    /** Where the brain's threats come from, for the tips footer. */
    fun threats(): Flow<BrainThreats> = inputs.map { (brain, _) -> brain.context.threatSource() }.distinctUntilChanged()

    fun items(index: Int): Flow<Load<ItemAdvice>> = results { b, s -> b.itemsFor(s, index) }

    /** What players run on slot [index]'s Pokémon, next to its set; null with no usage for it. */
    fun popular(index: Int): Flow<Load<PopularSet?>> = results { b, s -> b.popularFor(s, index) }

    fun gaps(): Flow<Load<GapFill>> = results { b, s -> b.fillGaps(s) { ensureActive() } }

    private val _message = MutableStateFlow<String?>(null)
    /** The outcome of the last applied fix or tip ("Added Fake Out to Incineroar"), shown in the card for a few seconds. */
    val message: StateFlow<String?> = _message.asStateFlow()

    fun say(text: String?) { _message.value = text }
}

/** The editor's brain VM for this team and data version; keeps its slots in step with the editor. */
@Composable
internal fun rememberEditorBrain(data: GameData, state: TeamEditorUiState): EditorBrainViewModel {
    val container = LocalAppContainer.current
    val vm: EditorBrainViewModel = viewModel(
        key = "brain-${state.team.id}-${data.dataVersion}",
        factory = viewModelFactory { initializer { EditorBrainViewModel(container.brainHub.brains(data, state.team.id)) } },
    )
    LaunchedEffect(vm, state.team.slots) { vm.setSlots(state.team.slots) }
    return vm
}
