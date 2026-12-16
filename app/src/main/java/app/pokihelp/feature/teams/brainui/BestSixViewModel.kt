package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.PlanReadiness
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.core.domain.brain.TeamBrain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.pokihelp.feature.teams.teamRoster
import java.io.IOException
import java.util.UUID

sealed interface BestSixState {
    data object Idle : BestSixState
    data class Running(val progress: Float) : BestSixState
    data class Done(val team: BestTeam) : BestSixState
    data object Failed : BestSixState
}

const val BEST_SIX_NAME = "Best 6"

/** Best 6 offers this many teams, each at least two Pokémon apart. */
const val RESULT_TEAMS = 3

/** The result's teams, best first. */
fun teamsOf(best: BestTeam): List<BestTeam> = listOf(best) + best.others

/** The chosen plan; [around] is the Pokémon of "Around a Pokémon". Kept as "SUN" or "AROUND:charizard" for next time. */
data class PlanChoice(val plan: TeamPlan = TeamPlan.OVERALL, val around: String? = null) {
    /** "Around a Pokémon" has to know which one first. */
    val ready: Boolean get() = plan != TeamPlan.AROUND || around != null

    fun saved(): String = plan.name + around?.let { ":$it" }.orEmpty()

    companion object {
        fun of(saved: String?): PlanChoice {
            val plan = TeamPlan.entries.firstOrNull { it.name == saved?.substringBefore(':') } ?: return PlanChoice()
            return PlanChoice(plan, saved?.substringAfter(':', "")?.ifEmpty { null })
        }
    }
}

/** "Sun 1", then "Sun 2"...; the overall six keep their plain name. */
fun planTeamName(plan: TeamPlan, around: String?, existing: List<String>): String {
    if (plan == TeamPlan.OVERALL) return BEST_SIX_NAME
    val base = if (plan == TeamPlan.AROUND && around != null) "Around $around" else plan.label
    return generateSequence(1) { it + 1 }.map { "$base $it" }.first { it !in existing }
}

/**
 * Best 6 (spec 8.5) with a plan (Best 6 plans spec): first what the six should be best at, then one search at a time on
 * [dispatcher], cancellable; the result can be saved as a new team. [savedPlan] and [keepPlan] remember the choice.
 */
class BestSixViewModel(
    brains: Flow<TeamBrain>,
    owned: Flow<CollectionState>,
    private val store: TeamsStore,
    savedPlan: Flow<String?> = flowOf(null),
    private val keepPlan: suspend (String) -> Unit = {},
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    savedRules: Flow<String?> = flowOf(null),
    private val keepRules: suspend (String) -> Unit = {},
    private val data: GameData? = null,               // for Strong pairs; null leaves them out
    private val addOwned: suspend (String) -> Boolean = { false }, // "I have it": adds a species to My Pokémon
) : ViewModel() {
    private val brain = brains.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Owned species count; null until the collection is read. */
    val ownedCount: StateFlow<Int?> = owned.map { it.ids.size }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Owned species ids, so the "Around a Pokémon" picker lists them first. */
    val ownedIds: StateFlow<Set<String>> = owned.map { it.ids }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _state = MutableStateFlow<BestSixState>(BestSixState.Idle)
    val state: StateFlow<BestSixState> = _state.asStateFlow()

    private val _ownedOnly = MutableStateFlow(true)
    val ownedOnly: StateFlow<Boolean> = _ownedOnly.asStateFlow()
    fun setOwnedOnly(on: Boolean) { _ownedOnly.value = on }

    private val _choice = MutableStateFlow<PlanChoice?>(null)

    /** The chosen plan: the last one used until the user picks another. */
    val choice: StateFlow<PlanChoice> = combine(_choice, savedPlan.catch { emit(null) }) { picked, saved -> picked ?: PlanChoice.of(saved) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlanChoice())

    /** [around] null keeps the Pokémon already chosen. */
    fun choose(plan: TeamPlan, around: String? = null) { _choice.value = PlanChoice(plan, around ?: choice.value.around) }

    /** Each plan's readiness line; empty until worked out and when nothing is owned. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val readiness: StateFlow<Map<TeamPlan, PlanReadiness>> =
        combine(brain.filterNotNull(), _ownedOnly, ownedCount) { b, only, count -> Triple(b, only, count) }
            .mapLatest { (b, only, count) ->
                if (count == null || count == 0) emptyMap()
                else withContext(dispatcher) { try { b.planReadiness(only) { ensureActive() } } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyMap() } }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _rules = MutableStateFlow<BestSixRules?>(null)

    /** Must have, never use and required jobs: the last ones set until changed. */
    val rules: StateFlow<BestSixRules> = combine(_rules, savedRules.catch { emit(null) }) { set, saved -> set ?: BestSixRules.of(saved) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BestSixRules())

    fun setRules(r: BestSixRules) {
        _rules.value = r
        viewModelScope.launch { try { keepRules(r.saved()) } catch (e: IOException) { /* not remembered */ } }
    }

    /** Pairs of the player's Pokémon that help each other by rule, then "one away" pairs; empty without data or owned Pokémon. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pairs: StateFlow<List<StrongPair>> = ownedIds.mapLatest { ids ->
        val d = data
        if (d == null || ids.isEmpty()) emptyList() else withContext(dispatcher) { strongPairs(d, teamRoster(d), ids) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _picked = MutableStateFlow(0)

    /** Which of the result's teams is chosen: 0 the best, then the others. */
    val picked: StateFlow<Int> = _picked.asStateFlow()
    fun pick(i: Int) { _picked.value = i }

    /** The not-owned Pokémon that would lift the chosen team most; Loading while worked out, empty without a result. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val next: StateFlow<Load<List<NextPick>>> = combine(_picked, stateFlowOfDone()) { i, done -> done?.let { teamsOf(it).getOrNull(i) ?: it } }
        .mapLatest { team ->
            val b = brain.value
            if (team == null || b == null) Load.Ready(emptyList())
            else try { Load.Ready(withContext(dispatcher) { nextPicks(b, team) { ensureActive() } }) } catch (e: CancellationException) { throw e } catch (e: Exception) { Load.Failed }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    private fun stateFlowOfDone() = _state.map { (it as? BestSixState.Done)?.team }

    /** "I have it": into My Pokémon, so the next build can use it. */
    fun markOwned(id: String, onDone: (Boolean) -> Unit) { viewModelScope.launch { onDone(try { addOwned(id) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }) } }

    /** A strong pair's tap: the chosen plan, built around both. */
    fun buildAround(pair: StrongPair) {
        val c = choice.value
        val r = rules.value
        run(options(c, r).copy(mustInclude = (r.must + pair.a + pair.b).toSet(), exclude = r.never - pair.a - pair.b))
    }

    private fun options(c: PlanChoice, r: BestSixRules) = BestSixOptions(
        ownedOnly = _ownedOnly.value, plan = c.plan, around = c.around.takeIf { c.plan == TeamPlan.AROUND },
        mustInclude = r.must.toSet(), exclude = r.never, requiredJobs = r.jobs, teams = RESULT_TEAMS,
    )

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    /** The options of the last build, so "Try again without…" and "Keep and rebuild" add to them. */
    private var last = BestSixOptions()
    private var job: Job? = null
    private var saving = false

    fun build() {
        val c = choice.value
        if (!c.ready) return
        viewModelScope.launch { try { keepPlan(c.saved()) } catch (e: IOException) { /* the choice just isn't remembered */ } }
        run(options(c, rules.value))
    }

    /** Back to the plans, with the choice kept. */
    fun changePlan() = cancel()

    fun rebuildWithout(ids: Set<String>) = run(last.copy(ownedOnly = _ownedOnly.value, exclude = last.exclude + ids, mustInclude = last.mustInclude - ids))

    fun rebuildKeeping(ids: Set<String>) = run(last.copy(ownedOnly = _ownedOnly.value, mustInclude = ids, exclude = last.exclude - ids))

    private fun run(options: BestSixOptions) {
        job?.cancel()
        last = options
        _picked.value = 0
        _saveFailed.value = false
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

    /** Adds the result as a new team named after its plan at the top of the list, then hands its id back to open it. [nameOf]: a species' name. */
    fun save(nameOf: (String) -> String = { it }, onSaved: (String) -> Unit) {
        val best = (_state.value as? BestSixState.Done)?.team?.let { teamsOf(it).getOrNull(_picked.value) ?: it } ?: return
        if (saving) return
        saving = true
        val id = newId()
        val plan = last
        fun team(existing: List<Team>) = Team(id, planTeamName(plan.plan, plan.around?.let(nameOf), existing.map { it.name }), (best.slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE))
        viewModelScope.launch {
            val ok = try { store.update { listOf(team(it)) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            saving = false
            _saveFailed.value = !ok
            if (ok) onSaved(id)
        }
    }
}
