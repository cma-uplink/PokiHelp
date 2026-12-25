package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.anchorTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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

/** A team built around [name] saves as "Built around <name>". */
fun builtAroundName(name: String) = "Built around $name"

/** The most "Must have" Pokémon (spec 2026-12-25 idea 4): with the anchor that leaves at least one slot for the search. */
const val MUST_HAVE_MAX = 5

/** How many of the most used Pokémon "Skip the 10 most used" leaves out. */
const val SKIP_TOP_COUNT = 10

/** [id]'s team species: a Mega form's base (the team holds the stone), else [id] itself. */
fun teamSpeciesOf(data: GameData, id: String): String = anchorTarget(data, id)?.speciesId ?: id

/**
 * The [n] most used team species in [format], most used first. Megas are their own usage entries, so each maps to its team
 * species ([UsageMon.base], else [baseOf] for live ranks without one) and a species counts once.
 */
fun topUsageIds(format: UsageFormat?, baseOf: (String) -> String, n: Int = SKIP_TOP_COUNT): List<String> =
    format?.pokemon.orEmpty().sortedWith(compareBy({ it.rank }, { it.id })).map { it.base ?: baseOf(it.id) }.distinct().take(n)

/**
 * What Build team leaves out: [leaveOut], plus the [top] [SKIP_TOP_COUNT] with [skipTop], minus [mustHave] and the [anchor]
 * (its id and its team species from [baseOf]): the anchor and the must-haves are never left out.
 */
internal fun bestSixExclude(
    leaveOut: Collection<String>, skipTop: Boolean, top: List<String>, mustHave: Collection<String>, anchor: String?, baseOf: (String) -> String = { it },
): Set<String> {
    val keep = mustHave.toSet() + listOfNotNull(anchor, anchor?.let(baseOf))
    return (leaveOut + if (skipTop) top.take(SKIP_TOP_COUNT) else emptyList()).toSet() - keep
}

/**
 * Best 6 (spec 8.5): one search at a time on [dispatcher], cancellable; the result can be saved as a new team.
 * With an anchor (Build around, spec 2026-12-25) every build keeps that Pokémon and picks partners for it; [initialAnchor] comes from
 * the route, [nameOf] names it for the saved team.
 * The controls (spec 2026-12-25 idea 4) live here, so they reset when the screen closes: "Leave out", "Must have" and "Skip the
 * 10 most used", which reads [usageIds] (team species, most used first). [baseOf] gives a species' team species (a Mega anchor's base).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BestSixViewModel(
    brains: Flow<TeamBrain>,
    owned: Flow<CollectionState>,
    private val store: TeamsStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    initialAnchor: String? = null,
    private val nameOf: (String) -> String = { it },
    usageIds: Flow<List<String>> = flowOf(emptyList()),
    private val baseOf: (String) -> String = { it },
) : ViewModel() {
    private val brain = brains.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The most used team species, most used first; empty with no usage (the switch then has nothing to skip). */
    val topUsage: StateFlow<List<String>> = usageIds.catch { emit(emptyList()) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _leaveOut = MutableStateFlow(emptyList<String>())
    /** "Leave out": never in the team, in the order picked. */
    val leaveOut: StateFlow<List<String>> = _leaveOut.asStateFlow()

    private val _mustHave = MutableStateFlow(emptyList<String>())
    /** "Must have": always in the team, [MUST_HAVE_MAX] at most, never the anchor. */
    val mustHave: StateFlow<List<String>> = _mustHave.asStateFlow()

    private val _skipTop = MutableStateFlow(false)
    /** "Skip the 10 most used": leaves out the top [SKIP_TOP_COUNT] of [topUsage], but never the anchor or a must-have. */
    val skipTop: StateFlow<Boolean> = _skipTop.asStateFlow()
    fun setSkipTop(on: Boolean) { _skipTop.value = on }

    private fun isAnchor(id: String) = _anchor.value?.let { a -> id == a || id == baseOf(a) } == true

    /** Adds [id] to "Leave out" (and takes it off "Must have"), or takes it off again. */
    fun toggleLeaveOut(id: String) {
        if (isAnchor(id)) return
        if (id in _leaveOut.value) _leaveOut.update { it - id } else { _leaveOut.update { it + id }; _mustHave.update { it - id } }
    }

    /** Adds [id] to "Must have" (and takes it off "Leave out") while there is room, or takes it off again. The anchor is never one. */
    fun toggleMustHave(id: String) {
        if (isAnchor(id)) return
        if (id in _mustHave.value) _mustHave.update { it - id }
        else if (_mustHave.value.size < MUST_HAVE_MAX) { _mustHave.update { it + id }; _leaveOut.update { it - id } }
    }

    /** The species (base or Mega form id) the team is built around; null is plain Best 6. */
    private val _anchor = MutableStateFlow(initialAnchor)
    val anchor: StateFlow<String?> = _anchor.asStateFlow()

    /** What the anchor brings, its limits and its needs; null with no anchor or while the brain works it out. */
    val profile: StateFlow<AnchorProfile?> = combine(brain.filterNotNull(), _anchor) { b, a -> b to a }
        // A new anchor clears the old profile at once, so the page never shows one Pokémon's profile under another's name.
        .transformLatest { (b, a) -> emit(null); if (a != null) emit(runCatching { b.anchorProfile(a) }.getOrNull()) }
        .flowOn(dispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Picks (or with null clears) the anchor: any search stops and the page goes back to its idle state. */
    fun setAnchor(id: String?) {
        if (id == _anchor.value) return
        job?.cancel()
        job = null
        _anchor.value = id
        // The anchor is always in the team: never also a must-have or a leave-out.
        if (id != null) { val a = setOf(id, baseOf(id)); _mustHave.update { it - a }; _leaveOut.update { it - a } }
        last = BestSixOptions()
        _saveFailed.value = false
        _savedId.value = null
        _state.value = BestSixState.Idle
    }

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

    fun build() {
        val anchor = _anchor.value
        val must = _mustHave.value.toSet()
        run(BestSixOptions(
            ownedOnly = _ownedOnly.value, anchor = anchor, mustInclude = must,
            exclude = bestSixExclude(_leaveOut.value, _skipTop.value, topUsage.value, must, anchor, baseOf),
        ))
    }

    fun rebuildWithout(ids: Set<String>) = run(last.copy(ownedOnly = _ownedOnly.value, exclude = last.exclude + ids, mustInclude = last.mustInclude - ids))

    /** Keeps [ids] and the must-haves, and builds the rest again. */
    fun rebuildKeeping(ids: Set<String>) = run(last.copy(ownedOnly = _ownedOnly.value, mustInclude = ids + _mustHave.value, exclude = last.exclude - ids))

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

    /** Adds the result as a new team named "Best 6" (or "Built around <Name>") at the top of the list, then hands its id back to open it. */
    fun save(onSaved: (String) -> Unit) {
        val best = (_state.value as? BestSixState.Done)?.team ?: return
        if (saving) return
        _savedId.value?.let { return onSaved(it) } // saved already: open that team, never a copy
        saving = true
        val name = last.anchor?.let { builtAroundName(nameOf(it)) } ?: BEST_SIX_NAME
        val team = Team(newId(), name, (best.slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE))
        viewModelScope.launch {
            val ok = try { store.update { listOf(team) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            saving = false
            _saveFailed.value = !ok
            if (ok) { _savedId.value = team.id; onSaved(team.id) }
        }
    }
}
