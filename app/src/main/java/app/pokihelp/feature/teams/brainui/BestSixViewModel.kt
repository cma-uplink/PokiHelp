package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.brain.AnchorBrief
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestKind
import app.pokihelp.core.domain.brain.worstOf
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.rolePlan
import app.pokihelp.core.domain.brain.roleWarning
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.WhyNot
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.diffReasons
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.anchorBrief
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.brain.formKey
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.jobsOf
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.memberFacts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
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
import kotlinx.serialization.Serializable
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

/** The most "Other picks" one member card offers (spec 2026-12-25 idea 13). */
const val OTHER_PICKS_MAX = 3

/**
 * One "Other picks" row: [candidate] with its build for this team, the team score [change] it makes and one [reason];
 * [note], its fit with the team ([slotFit]: speed plan, Iron Ball, weather), and [rank], how far that moves it in the list.
 */
data class OtherPick(val candidate: Candidate, val change: Double, val reason: Reason?, val note: Reason? = null, val rank: Double = 0.0) {
    val speciesId: String get() = candidate.speciesId
}

/** [name], then "[name] (2)", "[name] (3)": the first no team in [existing] has. */
internal fun freeTeamName(name: String, existing: Collection<String>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name ($it)" }.first { it !in existing }

/**
 * Up to [limit] replacements for [team]'s slot [index]: the engine ranks partners for the team with that slot emptied
 * ([TeamBrain.fillGaps]), then the Species Clause leaves out all six (forms too), [exclude] drops left-out species and a Mega
 * Stone never joins another one. An item another slot holds gives way to the best free one (Item Clause). With [ownedOnly]
 * owned picks come first; then the biggest team score change, moved by the pick's fit with the other five ([slotFit]: a fast
 * pick on a Trick Room team drops, Cloud Nine on a rain team drops further); one of a male and female form. CPU work: call it off the main thread.
 */
internal fun otherPicks(
    brain: TeamBrain, team: BestTeam, index: Int, exclude: Set<String>, ownedOnly: Boolean, limit: Int = OTHER_PICKS_MAX, checkCancel: () -> Unit = {},
): List<OtherPick> {
    val data = brain.context.data
    val slots = team.slots
    val open = slots.mapIndexed { i, s -> if (i == index) TeamSlot() else s }
    val fill0 = brain.fillGaps(open, limit = limit * 3, checkCancel = checkCancel)
    // The replaced member's job (its Trick Room, Tailwind, Fake Out…): when no ranked pick does it, the best ones that do are asked
    // for by role, so the slot can offer a same-job swap ([withSameJob]).
    val roles = jobRolesOf(data, slots[index])
    // A ranked pick the Species Clause leaves out below (the replaced Pokémon itself) offers nothing.
    val nums = slots.mapNotNullTo(HashSet()) { s -> s.speciesId?.let(data.speciesById::get)?.num }
    val offered = (fill0.owned + fill0.notOwned).filter { s -> data.speciesById[s.candidate.speciesId]?.num !in nums && s.candidate.speciesId !in exclude }
    val missing = roles.firstOrNull { r -> offered.none { s -> memberFacts(data, s.candidate.slot)?.roles?.contains(r) == true } }
    val fill = missing?.let { r -> brain.fillGaps(open, r, SAME_JOB_PICKS + 1, checkCancel) }?.let { e -> fill0.copy(owned = fill0.owned + e.owned, notOwned = fill0.notOwned + e.notOwned) } ?: fill0
    val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    val held = open.mapNotNullTo(HashSet()) { it.item }
    val otherStone = held.any { it in stones }
    val others = open.filter { it.speciesId != null }
    return (fill.owned + fill.notOwned).asSequence()
        .filter { s ->
            val id = s.candidate.slot.speciesId
            val num = id?.let(data.speciesById::get)?.num
            num != null && num !in nums && id !in exclude && !(otherStone && s.candidate.slot.item in stones)
        }
        .distinctBy { it.candidate.speciesId }
        .map { s ->
            checkCancel()
            var slot = s.candidate.slot
            if (slot.item != null && slot.item in held) {
                val trial = open.mapIndexed { i, o -> if (i == index) slot.copy(item = null) else o }
                slot = slot.copy(item = brain.itemsFor(trial, index, 1).suggested.firstOrNull { it.itemId !in held && (!otherStone || it.itemId !in stones) }?.itemId)
            }
            val after = brain.score(open.mapIndexed { i, o -> if (i == index) slot else o }).total
            val fit = slotFit(data, others, slot)
            OtherPick(s.candidate.copy(slot = slot), after - team.score.total, s.reasons.firstOrNull { r -> fit.notes.none { it.text == r.text } }, fit.notes.firstOrNull(), fit.rank)
        }
        .toList()
        .sortedWith(compareBy({ ownedOnly && !it.candidate.owned }, { -(it.change + it.rank) }, { -it.change }, { it.speciesId }))
        .distinctBy { formKey(data.speciesById.getValue(it.speciesId)) }
        .let { ranked -> withSameJob(brain, slots[index], ranked, limit) }
}

/** Picks per slot that do the replaced member's job, kept in the list even when lower ranked ([withSameJob]). */
const val SAME_JOB_PICKS = 2

/** The support roles that make a member's job in a slot (Trick Room, Tailwind, Fake Out, redirection, Intimidate). */
private val JOB_ROLES = listOf(Role.TRICK_ROOM, Role.TAILWIND, Role.FAKE_OUT, Role.REDIRECTION, Role.INTIMIDATE)

/** [slot]'s job roles, most important first; empty for a plain attacker. */
internal fun jobRolesOf(data: GameData, slot: TeamSlot): List<Role> = memberFacts(data, slot)?.let { m -> JOB_ROLES.filter { it in m.roles } }.orEmpty()

/**
 * The first [limit] of [ranked], with up to [SAME_JOB_PICKS] picks that do [replaced]'s job (its Trick Room, Fake Out, redirection…;
 * an attacker for a plain attacker) moved in for the lowest others (coordinator 2026-12-27: every slot listed the same three meta
 * Pokémon). Rank order is kept.
 */
internal fun withSameJob(brain: TeamBrain, replaced: TeamSlot, ranked: List<OtherPick>, limit: Int): List<OtherPick> {
    val data = brain.context.data
    val roles = jobRolesOf(data, replaced)
    val attacker = roles.isEmpty() && memberFacts(data, replaced)?.let { app.pokihelp.core.domain.brain.Job.ATTACKER in jobsOf(it) } == true
    if (roles.isEmpty() && !attacker) return ranked.take(limit)
    val same = ranked.filter { p ->
        memberFacts(data, p.candidate.slot)?.let { m -> if (attacker) app.pokihelp.core.domain.brain.Job.ATTACKER in jobsOf(m) else roles.any { it in m.roles } } == true
    }.take(SAME_JOB_PICKS)
    val keep = LinkedHashSet<OtherPick>(same)
    for (p in ranked) { if (keep.size >= limit) break; keep += p }
    return ranked.filter { it in keep }
}

/**
 * [team] with [pick] in slot [index]: the team score, the grade and every member's reasons worked out again for the edited six
 * (each member's score diff, as Best 6 explains them; its old reasons when the diff is empty). A partner keeps its reasons for the
 * anchor; the swapped-in member has none of those, only its own [OtherPick.reason] when the diff says nothing. The anchor (slot 0) keeps its [role] in the new plan.
 */
internal fun swappedTeam(brain: TeamBrain, team: BestTeam, index: Int, pick: OtherPick, role: AnchorRole = AnchorRole.AUTO): BestTeam {
    val slots = team.slots.mapIndexed { i, s -> if (i == index) pick.candidate.slot else s }
    val score = brain.score(slots)
    val members = team.members.map { m ->
        val swapped = m.slotIndex == index
        val without = brain.score(slots.mapIndexed { i, s -> if (i == m.slotIndex) TeamSlot() else s })
        val old = if (swapped) listOfNotNull(pick.reason) else m.reasons
        val reasons = diffReasons(without, score, 3).ifEmpty { old }
        if (swapped) MemberPick(index, pick.candidate, reasons) else m.copy(candidate = m.candidate.copy(slot = slots[m.slotIndex]), reasons = reasons)
    }
    return team.copy(slots = slots, score = score, members = members, notOwnedCount = members.count { !it.candidate.owned }, plan = (brain as? DefaultTeamBrain)?.let { rolePlan(it, slots, role) ?: gamePlan(it, slots) },
        worst = (brain as? DefaultTeamBrain)?.let { worstOf(it, slots) })
}

/** [team] and its [BestTeam.alternatives], each with its style, lead and back: a chosen "Play it as" has them already, any other team gets its [gamePlan]. */
internal fun withPlans(brain: TeamBrain, team: BestTeam, checkCancel: () -> Unit = {}): BestTeam {
    val engine = brain as? DefaultTeamBrain ?: return team
    fun one(t: BestTeam) = if (t.plan != null) t else { checkCancel(); t.copy(plan = gamePlan(engine, t.slots, checkCancel)) }
    return one(team).copy(alternatives = team.alternatives.map(::one))
}

/** What the user chose on the setup: it survives a search, leaving the page while one runs, and the end of the process. */
@Serializable
data class BestSixChoices(
    val leaveOut: List<String> = emptyList(), val mustHave: List<String> = emptyList(), val skipTop: Boolean = false, val ownedOnly: Boolean = true,
    val anchor: String? = null, val roles: Map<String, AnchorRole> = emptyMap(),
)

/**
 * Best 6 (spec 8.5): one search at a time on [dispatcher], cancellable; the result can be saved as a new team. It lives in [scope], not in
 * its page: [BestSixSearch] keeps it, so a search goes on when the page is left (owner's answer 8). [onStart] hears that a search starts,
 * [onEnd] that one ended by itself (found a team or failed).
 * With an anchor (Build around, spec 2026-12-25) every build keeps that Pokémon and picks partners for it; [initialAnchor] comes from
 * the route, [nameOf] names it for the saved team.
 * The controls (spec 2026-12-25 idea 4) live here: "Leave out", "Must have" and "Skip the
 * 10 most used", which reads [usageIds] (team species, most used first). [baseOf] gives a species' team species (a Mega anchor's base).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BestSixSession(
    private val scope: CoroutineScope,
    brains: Flow<TeamBrain>,
    owned: Flow<CollectionState>,
    private val store: TeamsStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val initialAnchor: String? = null,
    private val nameOf: (String) -> String = { it },
    usageIds: Flow<List<String>> = flowOf(emptyList()),
    private val baseOf: (String) -> String = { it },
    private val known: (String) -> Boolean = { true },
    private val onStart: () -> Unit = {},
    private val onEnd: () -> Unit = {},
) {
    private val brain = brains.stateIn(scope, SharingStarted.Eagerly, null)
    /** The engine, for "Why not this one?"; null until it is ready. */
    val engine: StateFlow<TeamBrain?> get() = brain

    /** The most used team species, most used first; empty with no usage (the switch then has nothing to skip). */
    val topUsage: StateFlow<List<String>> = usageIds.catch { emit(emptyList()) }.stateIn(scope, SharingStarted.Eagerly, emptyList())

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
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** "Play it as" per anchor while the session lives: coming back to an anchor finds its choice again. */
    private val roles = MutableStateFlow(emptyMap<String, AnchorRole>())
    private fun roleNow() = _anchor.value?.let { roles.value[it] } ?: AnchorRole.AUTO
    val role: StateFlow<AnchorRole> = combine(_anchor, roles) { a, r -> r[a] ?: AnchorRole.AUTO }.stateIn(scope, SharingStarted.Eagerly, AnchorRole.AUTO)

    /** The anchor's set, what partners should bring and who beats it; null with no anchor or while it is worked out. */
    val brief: StateFlow<AnchorBrief?> = combine(brain.filterNotNull(), _anchor, role) { b, a, r -> Triple(b, a, r) }
        .transformLatest { (b, a, r) -> emit(null); if (a != null && b is DefaultTeamBrain) emit(runCatching { anchorBrief(b, a, r) }.getOrNull()) }
        .flowOn(dispatcher)
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Why the anchor does not suit the chosen role; null when it does. */
    val roleWarning: StateFlow<String?> = combine(brain.filterNotNull(), _anchor, role) { b, a, r -> Triple(b, a, r) }
        .transformLatest { (b, a, r) -> emit(null); if (a != null && b is DefaultTeamBrain) emit(runCatching { roleWarning(b, a, r) }.getOrNull()) }
        .flowOn(dispatcher)
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Picks "Play it as" for the anchor. A team on screen (or on its way) is built again for it, so none shows under another role. */
    fun setRole(role: AnchorRole) {
        val a = _anchor.value ?: return
        if (roleNow() == role) return
        roles.update { it + (a to role) }
        if (_state.value is BestSixState.Done || _state.value is BestSixState.Running) build()
    }

    /** Picks (or with null clears) the anchor: any search stops and the page goes back to its idle state. */
    fun setAnchor(id: String?) {
        if (id == _anchor.value) return
        job?.cancel()
        job = null
        _anchor.value = id
        // The anchor is always in the team: never also a must-have or a leave-out.
        if (id != null) { val a = setOf(id, baseOf(id)); _mustHave.update { it - a }; _leaveOut.update { it - a } }
        clearSwaps()
        left.clear()
        last = BestSixOptions()
        _saveFailed.value = false
        _savedId.value = null
        _state.value = BestSixState.Idle
    }

    /** Owned species count; null until the collection is read. */
    val ownedCount: StateFlow<Int?> = owned.map { it.ids.size }.stateIn(scope, SharingStarted.Eagerly, null)

    private val _state = MutableStateFlow<BestSixState>(BestSixState.Idle)
    val state: StateFlow<BestSixState> = _state.asStateFlow()

    private val _ownedOnly = MutableStateFlow(true)
    val ownedOnly: StateFlow<Boolean> = _ownedOnly.asStateFlow()
    fun setOwnedOnly(on: Boolean) { _ownedOnly.value = on }

    /** Everything chosen on the setup, for the saved state of the page. */
    val choices: Flow<BestSixChoices> = combine(combine(_leaveOut, _mustHave, _skipTop, ::Triple), _ownedOnly, _anchor, roles) { (out, must, skip), mine, a, r ->
        BestSixChoices(out, must, skip, mine, a, r)
    }

    /** Puts saved [choices] back, without the Pokémon the data no longer knows. The anchor the page was opened with stays. */
    fun restore(choices: BestSixChoices) {
        _anchor.value = initialAnchor ?: choices.anchor?.takeIf(known)
        roles.value = choices.roles.filterKeys(known)
        _leaveOut.value = choices.leaveOut.filter { known(it) && !isAnchor(it) }
        _mustHave.value = choices.mustHave.filter { known(it) && !isAnchor(it) }.take(MUST_HAVE_MAX)
        _skipTop.value = choices.skipTop
        _ownedOnly.value = choices.ownedOnly
    }

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    /** The team the last result was saved as, so the bar offers Open team instead of a second Save; null until saved. */
    private val _savedId = MutableStateFlow<String?>(null)
    val savedId: StateFlow<String?> = _savedId.asStateFlow()

    private val names = HashMap<String, String>()
    /** The name the team saved as [id] got: "Best 6", or "Best 6 (2)" when that one exists. */
    fun savedName(id: String): String = names[id] ?: BEST_SIX_NAME

    /** The options of the last build, for what looks at the team on screen. */
    private var last = BestSixOptions()
    private var job: Job? = null
    @Volatile private var runs = 0
    private var saving = false

    fun build() {
        val anchor = _anchor.value
        val must = _mustHave.value.toSet()
        run(BestSixOptions(
            ownedOnly = _ownedOnly.value, anchor = anchor, anchorRole = roleNow(), mustInclude = must,
            exclude = bestSixExclude(_leaveOut.value, _skipTop.value, topUsage.value, must, anchor, baseOf),
        ))
    }

    /** "Without…": [ids] join "Leave out", and the team is built again. */
    fun rebuildWithout(ids: Set<String>) {
        val out = ids.filterNot(::isAnchor)
        _leaveOut.update { (it + out).distinct() }
        _mustHave.update { it - out.toSet() }
        build()
    }

    /** "Keep…": [ids] join "Must have", and the rest is built again. */
    fun rebuildKeeping(ids: Set<String>) {
        val keep = ids.filterNot(::isAnchor)
        _mustHave.update { (keep + it).distinct().take(MUST_HAVE_MAX) }
        _leaveOut.update { it - keep.toSet() }
        build()
    }

    private fun run(options: BestSixOptions) {
        job?.cancel()
        clearSwaps()
        left.clear()
        last = options
        _saveFailed.value = false
        _savedId.value = null
        _state.value = BestSixState.Running(0f)
        onStart()
        val mine = ++runs
        job = scope.launch {
            val b = brain.filterNotNull().first()
            _state.value = try {
                BestSixState.Done(withContext(dispatcher) {
                    // A search that was stopped may still report once: only the newest one moves the bar.
                    val best = b.bestSix(options, { ensureActive() }) { p -> _state.update { if (it is BestSixState.Running && mine == runs) BestSixState.Running(p) else it } }
                    withPlans(b, best) { ensureActive() }
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                BestSixState.Failed
            }
            onEnd()
        }
    }

    /** Stops the search, or leaves the result, and goes back to the setup: every choice is kept. */
    fun cancel() {
        job?.cancel()
        job = null
        clearSwaps()
        _state.value = BestSixState.Idle
    }

    // Other picks (spec 2026-12-25 idea 13): per member, worked out only when its row opens, for the team on screen.
    private val alts = HashMap<Int, MutableStateFlow<Load<List<OtherPick>>>>()
    private val altJobs = HashMap<Int, Job>()
    private var altTeam: BestTeam? = null
    private var swapJob: Job? = null

    private val _swapped = MutableStateFlow(emptySet<Int>())
    /** Slots the user swapped by hand; their cards say "Your swap". Build again, Cancel and a new anchor clear them. */
    val swapped: StateFlow<Set<Int>> = _swapped.asStateFlow()

    /** The anchor's slot: the engine keeps it in slot 0, and it is never swapped. */
    private fun isAnchorSlot(index: Int) = last.anchor != null && index == 0

    /**
     * Other Pokémon that could take slot [index] of the result ([OTHER_PICKS_MAX] at most), worked out off the main thread the
     * first time it is asked for the team on screen; the anchor's slot has none. Loading until ready, Failed on an engine error.
     */
    fun alternatives(index: Int): StateFlow<Load<List<OtherPick>>> {
        val flow = alts.getOrPut(index) { MutableStateFlow(Load.Loading) }
        val team = (_state.value as? BestSixState.Done)?.team ?: return flow
        if (team !== altTeam) { resetAlternatives(); altTeam = team }
        if (isAnchorSlot(index)) { flow.value = Load.Ready(emptyList()); return flow }
        if (altJobs[index] == null) {
            val exclude = last.exclude + _leaveOut.value
            val ownedOnly = last.ownedOnly
            altJobs[index] = scope.launch {
                val b = brain.filterNotNull().first()
                flow.value = try {
                    Load.Ready(withContext(dispatcher) { otherPicks(b, team, index, exclude, ownedOnly, checkCancel = { ensureActive() }) })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Load.Failed
                }
            }
        }
        return flow
    }

    /** Puts [pick] in slot [index] (never the anchor's): the result, its grade and reasons update, and Save saves the edited six. */
    fun swapIn(index: Int, pick: OtherPick) {
        val done = _state.value as? BestSixState.Done ?: return
        if (isAnchorSlot(index) || index !in done.team.slots.indices || swapJob?.isActive == true) return
        swapJob = scope.launch {
            val b = brain.filterNotNull().first()
            val team = try { withContext(dispatcher) { swappedTeam(b, done.team, index, pick, last.anchorRole) } } catch (e: CancellationException) { throw e } catch (e: Exception) { return@launch }
            if (_state.value !== done) return@launch // a new build or a cancel came first
            val before = SwapUndo(done.team.slots[index].speciesId, pick.speciesId, done, _swapped.value, _savedId.value)
            // Clear the saved state before the swap shows, so no one sees the edited six with the old saved id.
            _saveFailed.value = false
            _savedId.value = null
            _state.value = BestSixState.Done(team)
            _swapped.update { it + index }
            _undo.value = before
        }
    }

    /** What the last swap changed, so the screen can offer Undo: [out] left, [into] came in. */
    class SwapUndo(val out: String?, val into: String, internal val state: BestSixState.Done, internal val swapped: Set<Int>, internal var savedId: String?)

    private val _undo = MutableStateFlow<SwapUndo?>(null)
    /** The last swap ("Other picks" or "Use it anyway") while it can be taken back; a new swap replaces it, a new build clears it. */
    val undo: StateFlow<SwapUndo?> = _undo.asStateFlow()

    /** Takes [swap] back: the team, its hand swaps and its saved state as they were. Does nothing once another change came. */
    fun undoSwap(swap: SwapUndo) {
        if (_undo.value !== swap) return
        clearSwaps()
        _savedId.value = swap.savedId
        _swapped.value = swap.swapped
        _state.value = swap.state
    }

    /** The bar about [swap] is gone: nothing to undo any more. */
    fun swapSeen(swap: SwapUndo) { if (_undo.value === swap) _undo.value = null }

    /** The places "Why not this one?" leaves alone: the anchor and the must-haves of the build on screen. */
    fun keptSlots(team: BestTeam): Set<Int> = team.slots.indices.filterTo(HashSet()) { isAnchorSlot(it) || team.slots[it].speciesId in last.mustInclude }

    /** "Use it anyway": puts [why]'s Pokémon in with its set, as a hand swap. */
    fun useAnyway(why: WhyNot) {
        val index = why.replaced ?: return
        val slot = why.slots?.getOrNull(index) ?: return
        val owned = brain.value?.context?.owned.orEmpty().any { it.speciesId == slot.speciesId }
        swapIn(index, OtherPick(Candidate(slot, owned, BuildSource.PROPOSED), (why.after ?: why.before) - why.before, why.wins.firstOrNull()))
    }

    private fun resetAlternatives() {
        altJobs.values.forEach { it.cancel() }
        altJobs.clear()
        alts.values.forEach { it.value = Load.Loading }
        altTeam = null
    }

    /** The hand swaps and the saved id of the teams not on screen, so going back to one finds it as it was left. */
    private val left = HashMap<BestKind, Pair<Set<Int>, String?>>()

    /** Shows the build's team of [kind] ([BestTeam.alternatives]) in place of the one on screen, which joins the others as it is now. */
    fun showKind(kind: BestKind) {
        val team = (_state.value as? BestSixState.Done)?.team ?: return
        val next = team.alternatives.firstOrNull { it.kind == kind } ?: return
        left[team.kind] = _swapped.value to _savedId.value
        val (swaps, saved) = left.remove(kind) ?: (emptySet<Int>() to null)
        clearSwaps()
        _saveFailed.value = false
        _savedId.value = saved
        _swapped.value = swaps
        val rest = listOf(team.copy(alternatives = emptyList())) + team.alternatives.filter { it !== next }
        _state.value = BestSixState.Done(next.copy(alternatives = rest.sortedBy { it.kind }))
    }

    private fun clearSwaps() {
        swapJob?.cancel()
        swapJob = null
        resetAlternatives()
        _swapped.value = emptySet()
        _undo.value = null
    }

    /** Adds the result as a new team named "Best 6" (or "Built around <Name>") at the top of the list, then hands its id back. The result stays (owner's answer 9). */
    fun save(onSaved: (String) -> Unit = {}) {
        val best = (_state.value as? BestSixState.Done)?.team ?: return
        if (saving) return
        _savedId.value?.let { return onSaved(it) } // saved already: open that team, never a copy
        saving = true
        val name = last.anchor?.let { builtAroundName(nameOf(it)) } ?: BEST_SIX_NAME
        var team = Team(newId(), name, (best.slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE))
        scope.launch {
            val ok = try { store.update { teams -> team = team.copy(name = freeTeamName(name, teams.map { it.name })); listOf(team) + teams } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            saving = false
            if (ok) names[team.id] = team.name
            markSaved(best, team.id.takeIf { ok })
            if (ok) onSaved(team.id)
        }
    }

    /** The write of [best] ended: only that team is saved as [id] (null: it failed), and not one that a swap or another kind put on screen meanwhile. */
    private fun markSaved(best: BestTeam, id: String?) {
        val now = (_state.value as? BestSixState.Done)?.team ?: return
        val undo = _undo.value
        if (now.slots == best.slots) { _saveFailed.value = id == null; _savedId.value = id }
        else if (undo != null && undo.state.team.slots == best.slots) undo.savedId = id // taking the swap back finds it saved
        else if (now.alternatives.any { it.kind == best.kind && it.slots == best.slots }) left[best.kind] = (left[best.kind]?.first ?: emptySet()) to id
    }
}
