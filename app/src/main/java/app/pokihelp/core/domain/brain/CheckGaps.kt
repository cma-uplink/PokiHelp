package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.damage.priorityLands
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import kotlin.math.roundToInt

/** What a fix changes, in the words of its row: "Change a move", "Change item", "Change ability", "Change nature", "Change Stat Points", "Swap a Pokémon". */
enum class FixKind(val label: String) {
    MOVE("Change a move"), ITEM("Change item"), ABILITY("Change ability"), NATURE("Change nature"), POINTS("Change Stat Points"), SWAP("Swap a Pokémon")
}

/**
 * One fix for a gap: [line] reads "Garchomp: Dragon Claw → Iron Head" (a swap: "Garchomp → Landorus"), [why] says what it does
 * ("hits Fairy super effectively; Garchomp keeps its Ground and Dragon STAB"), [gain] is what the team score rises by. [change] is
 * Improve team's own row; apply it with [applyChanges] as one edit (one Undo step).
 */
data class GapFix(
    val kind: FixKind, val line: String, val why: String, val gain: Double, val change: Change, val swapIn: TeamSlot? = null,
    /** The team's grade after the fix, as the brain scores it ([TeamScore.grade], S gate included); null below six members. */
    val grade: Grade? = null,
)

/**
 * One thing the next Pokémon of a team with an empty slot could bring: a weak spot's [type] to resist (shown as its type badge), or a
 * missing job or an unanswered threat in a few [words] ("Fake Out", "Incineroar"). [words] is also what is spoken (the type's name).
 */
data class CoverNeed(val key: String, val words: String, val type: String? = null)

/** How far Check gaps got with one gap: its own fixes (move, item, ability, nature) not looked for yet, its swaps not looked for yet, or done. */
enum class GapStage { OWN, SWAPS, DONE }

/**
 * One real gap: a one-line [title] ("Weak to Fairy: 4 of 6"), how much it costs the team score ([severity]), up to 3 fixes and how far
 * the search for them got ([stage]). [why]: when the search is done and found no fix, one sentence on why ("None of your six learns
 * Fake Out."); null when the gap has no words of its own. [fixedAbove]: the [GapFix.line] of a fix shown under a more serious gap
 * that closes this one too (its best one), so the sheet can say "Also fixes" under that fix; null when none does.
 */
data class TeamGap(
    val key: String, val title: String, val severity: Double, val fixes: List<GapFix>,
    val stage: GapStage = GapStage.DONE, val why: String? = null, val fixedAbove: String? = null,
    /** What the gap's own score part got, "1 of 4", for a gap that is one part's points; null for the others. */
    val points: String? = null,
    /** For the Switch-ins gap, whose [title] names only the worst attack: how many attacks have no safe switch-in; 0 for the others. */
    val open: Int = 0,
)

/**
 * Check gaps' answer: the team score now, the gaps most serious first (none: the team has no big gap), and whether time ran out.
 * [searching]: some gap is not done yet (out of time, or only its own fixes were asked for). [cover]: for a team with an empty slot,
 * what its next Pokémon should cover (weak types, then missing jobs, then unanswered threats); empty for a full team.
 */
data class GapReport(
    val before: Double, val gaps: List<TeamGap>, val timedOut: Boolean = false, val cover: List<CoverNeed> = emptyList(),
    /** The team's grade now ([TeamScore.grade]). */
    val beforeGrade: Grade? = null,
    /** Speed ties inside the team that matter ([ownOrder]), shown after the gaps: they are no hole in the team, so they never count as one. */
    val orders: List<TeamGap> = emptyList(),
) {
    val searching: Boolean get() = gaps.any { it.stage != GapStage.DONE }
}

/** Own fixes (move, item, ability, nature) run at most this long (wall clock); the sheet shows them, then looks for swaps. */
const val GAP_BUDGET_MS = 10_000L
/** The whole check, swaps included, runs at most about this long; "Check again" gets this much more. CheckGapsTest measures the JVM time. */
const val GAP_TOTAL_MS = 20_000L
/** Check gaps runs for a team of at least this many: with fewer there is no team to judge yet. */
const val GAPS_MIN_MEMBERS = 3
/** Things the next Pokémon should cover, at most. */
const val MAX_COVER = 6
/** Gaps shown at most, most serious first. */
const val MAX_GAPS = 6
/** Fixes shown per gap at most. */
const val FIXES_PER_GAP = 3
/** A gap that costs less than this many team score points is not a big gap. */
private const val MIN_SEVERITY = 0.5
/** A fix must raise the team score by more than this. */
private const val MIN_FIX_GAIN = 0.05
/** Moves tried per member for a gap, best first by the team-aware move value. */
private const val MOVES_PER_MEMBER = 6
/** Move changes per gap scored in full (12 duels each), best first by the cheap cut. */
private const val FULL_MOVES_PER_GAP = 5
/** Members whose swap is tried for any gap: the weakest ones. A weak spot or a threat also tries the members it is about. */
private const val SWAP_SLOTS = 2
/** Fixes per gap scored in full, from the best estimates: one more than a gap shows. */
private const val FULL_FIXES = FIXES_PER_GAP + 1
/** Items tried per member for one matchup's fix, most used first (beside the berries that soften the foe's attacks). */
private const val FIX_ITEMS = 6
/** Severity of a speed-plan clash (too fast for Trick Room, a weather fight) and of a member not slowed for Trick Room. */
private const val CLASH_SEVERITY = 2.0
private const val UNSLOWED_SEVERITY = 1.5
/** A Speed tie inside the team ([ownOrder]): it shows last. */
private const val ORDER_SEVERITY = 0.5

/**
 * The [pickFit] warnings that are real team gaps: too fast for Trick Room, Trick Room against a fast team, a weather fight. "Slow even
 * with Tailwind" stays a pick hint: a slow Fake Out or Sucker Punch user on a Tailwind team is normal.
 */
private val PLAN_CLASHES = setOf("fit:toofast", "fit:clash", "fit:negate", "fit:negated", "fit:weather")

/** A threat gap's title start when no member answers it: "No answer to Incineroar". */
private const val NO_ANSWER = "No answer to "

/** How a threat line starts when the team only half handles it. */
internal const val FEW_ANSWERS = "Few good answers to"

/** The missing jobs a new member could bring, in the cover row's words. */
private val COVER_JOBS = mapOf("fakeout" to "Fake Out", "speed" to "Speed control", "intimidate" to "Intimidate", "redirect" to "Redirection")

/** Thrown by the clock; caught in [checkGaps]. No stack trace: it is control flow. */
private class GapTimeUp : RuntimeException(null, null, false, false)

/**
 * Check gaps (owner 2026-12-25): the team's real gaps, read from the team score's own reasons (weak spots shared by 3 or more, threats
 * with no answer or one, missing Fake Out / speed control / Intimidate / redirection / Protect, offense holes) plus speed-plan problems
 * ([pickFit] clashes, a Trick Room member that is not slowed). Each gap gets up to [FIXES_PER_GAP] concrete fixes, ranked by how much
 * the team score rises, that each really close or shrink it: a move ([FitRules]: learnable, on its side, no new rule break), the item,
 * the ability, the nature; a swap ([partners], as Improve team) only when fewer than three of those exist, and only with time left.
 * Kept move places never change; the [anchor]'s slot (a "Built around" team) is never swapped out. Team rules ([improveClash]) hold.
 * Both steps in one budget; the sheet runs them one after the other with [GapCheck].
 */
fun checkGaps(brain: TeamBrain, slots: List<TeamSlot>, anchor: String? = null, budgetMs: Long = GAP_TOTAL_MS, checkCancel: () -> Unit = {}): GapReport =
    GapCheck.fresh(brain, slots, anchor).swaps(budgetMs, checkCancel = checkCancel)

/**
 * One team's Check gaps in two steps that share their caches (owner 2026-12-25): [own] finds the gaps and their own fixes, [swaps]
 * then looks for swaps where a gap has fewer than [FIXES_PER_GAP] (finishing the own fixes first if [own] ran out of time). Each step
 * stops at its budget and the next call carries on where it stopped, so "Check again" is quick. [of] keeps the last few checks for
 * the same brain, so reopening the sheet or undoing a fix gives the answer at once. Calls on one check run one at a time.
 */
class GapCheck private constructor(private val brain: TeamBrain, private val team: List<TeamSlot>, private val anchor: String?, guard: ChangeGuard? = null) {
    private val search: GapSearch? by lazy { (brain as? DefaultTeamBrain)?.let { GapSearch(it, team, anchor, guard) } }

    /** The gaps and their own fixes; a gap that may still get a swap is [GapStage.SWAPS]. */
    fun own(budgetMs: Long = GAP_BUDGET_MS, onStep: (done: Int, of: Int) -> Unit = { _, _ -> }, checkCancel: () -> Unit = {}): GapReport = run(false, budgetMs, onStep, checkCancel)

    /** The own fixes still missing, then the swaps. */
    fun swaps(budgetMs: Long = GAP_TOTAL_MS, onStep: (done: Int, of: Int) -> Unit = { _, _ -> }, checkCancel: () -> Unit = {}): GapReport = run(true, budgetMs, onStep, checkCancel)

    private fun run(swaps: Boolean, budgetMs: Long, onStep: (Int, Int) -> Unit, checkCancel: () -> Unit): GapReport =
        search?.run(swaps, budgetMs, onStep, checkCancel) ?: brain.score(team).let { GapReport(it.total, emptyList(), beforeGrade = it.grade) }

    companion object {
        /** Checks kept, most recent last. */
        private const val KEPT = 4
        private val recent = LinkedHashMap<Pair<List<TeamSlot>, String?>, GapCheck>()

        private fun padded(slots: List<TeamSlot>) = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

        /** The check for this team, kept from before when the brain is the same (a new brain drops the old ones). */
        fun of(brain: TeamBrain, slots: List<TeamSlot>, anchor: String? = null): GapCheck = synchronized(recent) {
            val team = padded(slots)
            recent.values.removeAll { it.brain !== brain }
            val key = team to anchor
            val check = recent.remove(key) ?: GapCheck(brain, team, anchor)
            recent[key] = check
            while (recent.size > KEPT) recent.remove(recent.keys.first())
            check
        }

        /** A check of its own: nothing shared but the brain's own caches. No fix breaks [guard] (the player's locks and change limit). */
        fun fresh(brain: TeamBrain, slots: List<TeamSlot>, anchor: String? = null, guard: ChangeGuard? = null) = GapCheck(brain, padded(slots), anchor, guard)
    }
}

/** [GapSearch.weakness]: the swaps and the set changes, best first, and the member that makes room first ([out]; null: nobody may leave). */
internal class TypeMend(val swaps: List<GapFix>, val sets: List<GapFix>, val out: Int?)

/** A swap against a weakness may cost the grade this much and still be named. */
private const val MEND_SLACK = 6.0
private const val MEND_SETS = 2
/** Swaps against a weakness scored in full. */
private const val MEND_TRIES = 6

/** A changed team as a fix check reads it: the slots, the members (the changed one may lack its duels) and the score. */
internal class Eval(val slots: List<TeamSlot>, val members: List<Member>, val score: TeamScore)

internal class GapSearch(val b: DefaultTeamBrain, val team: List<TeamSlot>, anchor: String?, private val guard: ChangeGuard? = null) {
    val data = b.data
    val score = b.score(team)
    val before = score.total
    /** The team by the quick estimate: every change is tried and compared on it, and what a row says it gains is in full ([gainOf]). */
    val quick = b.estimate(team)
    val members: List<Member?> = team.map { b.member(it) }
    val ms = members.filterNotNull()
    val filled = team.indices.filter { members[it] != null }
    val rules: Map<Int, FitRules> = filled.mapNotNull { i -> b.fitRules(team, i)?.let { i to it } }.toMap()
    val frozen = anchorSlot(data, team, anchor)
    val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
    /** The running step's clock and cancel check ([run] sets them). */
    private var deadline = 0L
    private var checkCancel: () -> Unit = {}

    fun tick() { checkCancel(); if (System.nanoTime() > deadline) throw GapTimeUp() }
    fun with(i: Int, s: TeamSlot) = team.toMutableList().also { it[i] = s }
    fun name(i: Int) = displayName(data, team[i].speciesId!!)
    fun moveName(id: String?) = id?.let { data.movesById[it]?.name ?: it } ?: "Empty"
    fun itemName(id: String?) = id?.let { data.itemsById[it]?.name ?: it } ?: "No item"
    fun abilityName(id: String?) = id?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability"
    fun part(s: TeamScore, p: Part) = s.parts.firstOrNull { it.part == p }?.points ?: 0.0

    /** Every changed team estimated once with all its duels: the same ability or nature change comes up for several gaps. */
    private val fullCache = HashMap<Pair<Int, TeamSlot>, Eval>()
    fun full(i: Int, s: TeamSlot): Eval = fullCache.getOrPut(i to s) {
        tick()
        val next = with(i, s)
        val mm = b.membersOf(next)
        Eval(next, mm, b.scorer.score(mm, explain = false, deep = false))
    }

    /** The full score with slot [i] as [s], once: what the fix row shows. */
    private val afterCache = HashMap<Pair<Int, TeamSlot>, TeamScore>()
    fun after(i: Int, s: TeamSlot): TeamScore = afterCache.getOrPut(i to s) { tick(); b.score(with(i, s)) }

    /**
     * The best [FULL_FIXES] of [found] (by estimated gain) with their full gain, best first; one the battles turn below [Gap.minGain] goes.
     */
    fun gainOf(g: Gap, found: List<Pair<Option, Double>>): List<Pair<Option, Double>> = found.sortedByDescending { it.second }.take(FULL_FIXES)
        .map { (o, _) -> o to after(o.slot, o.next).total - before }.filter { it.second > g.minGain }.sortedByDescending { it.second }

    /** Member facts without duels, cached: the cheap cut reads only the parts that need no duels. */
    private val bareCache = HashMap<TeamSlot, Member?>()
    fun bare(s: TeamSlot) = bareCache.getOrPut(s) { memberFacts(data, s) }

    /** The team with slot [i] as [s], its member without duels; with [cheapBase] the gain is exact on every part but Meta threats. */
    fun cheap(i: Int, s: TeamSlot): Eval? {
        val m = bare(s) ?: return null
        val mm = filled.map { j -> if (j == i) m else members[j]!! }
        return Eval(with(i, s), mm, b.scorer.score(mm, explain = false, deep = false))
    }
    private val cheapBase = HashMap<Int, Double>()
    fun cheapGain(i: Int, e: Eval) = e.score.total - cheapBase.getOrPut(i) { cheap(i, team[i])?.score?.total ?: quick.total }

    /** Answers to threat [k] the way the Meta threats part counts them. */
    fun answers(mm: List<Member>, k: Int): Double {
        val tr = mm.any { Role.TRICK_ROOM in it.roles }
        return mm.sumOf { answerOf(it.cellsOn(mm, tr, b.doubles).getOrElse(k) { 0.0 }) }
    }

    /**
     * One gap as found. [fixed] tells whether a changed team closes or shrinks it; [cheapFixed] is the same check on a cheap [Eval]
     * when it can tell (null: only a full score can, as for a threat). [moveFits] picks the moves worth trying for it; [moveFirst]
     * ranks move changes before the full score (default: the cheap gain). [swapFrom]: members a swap is tried for besides the weakest
     * (the ones weak to the type, the ones that lose to the threat); [swapKeep] keeps the partners for them that can help (not weak to
     * it, better against it). [explain]: the sentence shown when the gap gets no fix.
     */
    inner class Gap(
        val key: String, val title: String, val severity: Double,
        val fixed: (Eval) -> Boolean,
        val cheapFixed: ((Eval) -> Boolean)? = fixed,
        val moveFits: ((Int, Move) -> Boolean)? = null,
        val moveWhy: (Int, Move) -> String = { _, _ -> "" },
        val moveFirst: ((Int, TeamSlot) -> Double?)? = null,
        val items: (Int) -> List<String> = { emptyList() },
        val natures: Boolean = false,
        val slots: Set<Int>? = null, // only these members' changes count (a speed-plan problem is one member's)
        val minGain: Double = MIN_FIX_GAIN, // a slower nature for Trick Room may only hold the score: the duels may not tell
        val swaps: Boolean = true,
        val swapFrom: List<Int> = emptyList(),
        val swapKeep: ((Int, Member) -> Boolean)? = null,
        val explain: (Gap) -> String? = { null },
        /** A move change never takes out a key move ([keyMove]: Protect, a job move, the last same-type attack of a type). */
        val keepKeyMoves: Boolean = false,
        /** Whether member [Int]'s new [Move] may go in move place [Int] (null: any place); Improve's rules for an answer gap. */
        val placeFits: ((Int, Move, Int) -> Boolean)? = null,
    ) {
        /** Members with a legal move change for this gap (some came up, none raised the score): read by [explain]. */
        val fitting = HashSet<Int>()
    }

    /** The gap a threat leaves: closed or shrunk by a change that adds an answer to threat [k]. */
    fun threatGap(
        k: Int, title: String, severity: Double, minGain: Double = MIN_FIX_GAIN,
        items: (Int) -> List<String> = { emptyList() }, placeFits: ((Int, Move, Int) -> Boolean)? = null,
    ): Gap {
        val threat = b.threats[k]
        val had = answers(ms, k)
        fun cell(i: Int) = members[i]!!.cellsOn(ms, trickRoom, b.doubles).getOrElse(k) { 0.0 }
        return Gap("threat:${threat.id}", title, severity, fixed = { e -> answers(e.members, k) > had + 1e-9 }, cheapFixed = null,
            moveFits = { i, m -> m.category != "Status" && (b.mult(AbilityEffects.typeAfterAbility(members[i]?.ability, m), threat.types) > 1.0 || priorityLands(m, members[i]?.ability, threat.ability)) },
            moveWhy = { _, _ -> "answers ${threat.name}" },
            // The one duel that matters, before the 12: a change that doesn't win it more is never scored in full.
            moveFirst = { i, s ->
                val m = bare(s) ?: return@Gap null
                val now = weighted(foeCells(data, m, threat, b.doubles), threat)[if (trickRoom && m.slow) 1 else 0]
                val was = cell(i)
                if (now > was) now - was else null
            },
            natures = true, minGain = minGain, items = items, placeFits = placeFits,
            // The members that do worst against it, swapped for partners that do better.
            swapFrom = filled.sortedBy(::cell).take(SWAP_SLOTS + 1),
            swapKeep = { i, m -> (if (trickRoom && m.slow) m.cellsTr else m.cells).getOrElse(k) { 0.0 } > cell(i) })
    }

    /**
     * One matchup's fixes ([fixFor]): the changes of a member's own set that add an answer to threat [k], else the swaps that do, best
     * team score first. None costs the team score anything. [ok]: the caller's rules on the changed slot, read before the full score;
     * [locked] members never change. Null when [budgetMs] ran out first: the next call carries on from the caches.
     */
    @Synchronized
    fun fixesFor(k: Int, locked: Set<Int>, budgetMs: Long, checkCancel: () -> Unit, ok: (Int, TeamSlot) -> Boolean): List<GapFix>? {
        this.checkCancel = checkCancel
        deadline = System.nanoTime() + budgetMs * 1_000_000
        val threat = b.threats[k]
        val hits = threat.damaging.map { AbilityEffects.typeAfterAbility(threat.ability, it) }
        val g = threatGap(k, "", 0.0, minGain = -1e-9,
            items = { i -> b.builds.usageOf(team[i])?.items.orEmpty().map { it.first.id }.filter { it !in b.megaStones && it !in data.notInChampionsItems }.take(FIX_ITEMS) + RESIST_BERRY.filterKeys { t -> t in hits && members[i]!!.takesFrom(t) > 1.0 }.values },
            // Protect may go when the set's rules let it ([FitRules]); a job, a status move or the last attack of its own type never does.
            placeFits = { i, m, p ->
                val mm = members[i]!!
                (team[i].moves[p] in PROTECT_MOVES || !keyMove(data, mm, team[i], p)) && !repeatsType(data, mm, team[i], p, m)
            })
        // The one duel that matters before the member's other duels: a change that doesn't win it is dropped here.
        fun wins(o: Option): Boolean = winsCache.getOrPut(Triple(k, o.slot, o.next)) {
            tick()
            val m = bare(o.next) ?: return@getOrPut false
            if (m.ownWeather != null || m.drawback != null) return@getOrPut true // its duels depend on its teammates
            beats(weighted(foeCells(data, m, threat, b.doubles), threat)[if (m.slow && with(o.slot, o.next).any { "trickroom" in it.moves }) 1 else 0])
        }
        fun best(options: List<Option>): List<GapFix> {
            val left = options.distinctBy { it.slot to it.next }.filter { it.slot !in locked && wins(it) && ok(it.slot, it.next) }.mapNotNull { o ->
                val e = full(o.slot, o.next)
                (o to e.score.total - quick.total).takeIf { g.fixed(e) }
            }
            return gainOf(g, left).map { (o, gain) -> fix(g, o.kind, o.slot, o.next, o.why, gain) }
        }
        return try {
            best(candidates(g)).ifEmpty {
                val from = (g.swapFrom.filter { it in open } + byWorth(open).take(SWAP_SLOTS)).distinct().filter { it !in locked }
                best(from.flatMap { i -> partnersFor(g, i).map { Option(FixKind.SWAP, i, it, "") } }.filter { improveClash(data, with(it.slot, it.next), team) == null })
            }
        } catch (_: GapTimeUp) {
            null
        }
    }

    private val winsCache = HashMap<Triple<Int, Int, TeamSlot>, Boolean>()

    fun gaps(): List<Gap> = buildList {
        val n = ms.size
        // Weak spots shared by 3 or more.
        for (t in ALL_TYPES.indices) {
            val (_, weak) = b.scorer.typeNet(ms, t)
            if (weak < 3) continue
            val type = ALL_TYPES[t]
            val cost = -(score.parts.firstOrNull { it.part == Part.TYPE_BALANCE }?.reasons?.firstOrNull { it.key.startsWith("weak:$type:") }?.points ?: 0.0)
            val penalty = b.scorer.typePenalty(ms, t)
            add(Gap("weak:$type", "Weak to $type: $weak of $n", maxOf(cost, 1.0), fixed = { e ->
                b.scorer.typeNet(e.members, t).second < weak || b.scorer.typePenalty(e.members, t) < penalty
            }, items = { i -> listOfNotNull(RESIST_BERRY[type]?.takeIf { (members[i]?.takes?.get(t) ?: 0.0) > 1.0 }) },
                swapFrom = filled.filter { members[it]!!.takes[t] > 1.0 }, swapKeep = { _, m -> m.takes[t] <= 1.0 },
                explain = { weakSpotWhy(b, team, type) }))
        }
        // Threats with no answer, or one.
        score.parts.firstOrNull { it.part == Part.THREATS }?.reasons.orEmpty().filter { it.points < 0 }.forEach { r ->
            val id = r.key.split(':').getOrNull(1) ?: return@forEach
            val k = b.threats.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return@forEach
            val title = when {
                r.key.endsWith(":0") -> "$NO_ANSWER${b.threats[k].name}"
                r.text.startsWith(FEW_ANSWERS) -> "$FEW_ANSWERS ${b.threats[k].name}"
                else -> "One answer to ${b.threats[k].name}"
            }
            add(threatGap(k, title, -r.points))
        }
        // Missing jobs.
        fun job(p: Part, key: String, title: String, why: String, fits: (Move) -> Boolean, natures: Boolean = false, explain: (Gap) -> String? = { null }) {
            val was = part(quick, p)
            val lost = b.scorer.max(p) - was
            if (lost < MIN_SEVERITY) return
            add(Gap(key, title, lost, fixed = { e -> part(e.score, p) > was + 1e-9 }, moveFits = { _, m -> fits(m) },
                moveWhy = { _, m -> why.ifEmpty { "adds ${m.name}" } }, natures = natures, explain = explain))
        }
        fun firstBad(p: Part) = score.parts.firstOrNull { it.part == p }?.reasons?.firstOrNull { it.points < 0 }?.text
        job(Part.FAKE_OUT, "fakeout", "No Fake Out", "brings Fake Out", { it.id == FAKE_OUT }, explain = { g -> learnsWhy(data, team, listOf(FAKE_OUT), g.fitting, b.bans.moves) })
        job(Part.SPEED_CONTROL, "speed", firstBad(Part.SPEED_CONTROL) ?: "Little speed control", "", { m ->
            val k = MoveKinds.of(m)
            MoveKind.SPEED_CONTROL in k || MoveKind.TRICK_ROOM in k || MoveKind.TAILWIND in k
        }, natures = true)
        job(Part.INTIMIDATE, "intimidate", "No Intimidate", "", { false }, explain = { intimidateWhy(data, team) })
        job(Part.REDIRECTION, "redirect", firstBad(Part.REDIRECTION) ?: "No redirection", "brings redirection", { it.id in REDIRECT_MOVES },
            explain = { g -> learnsWhy(data, team, REDIRECT_MOVES, g.fitting, b.bans.moves) })
        job(Part.PROTECT, "protect", firstBad(Part.PROTECT) ?: "Few can Protect", "adds Protect", { it.id in PROTECT_MOVES })
        // Switch-ins (pivot spec 4): the heaviest attack nothing on the team switches into, fixed by a partner that does (a swap), or by
        // Wide Guard or redirection cover.
        firstBad(Part.SWITCH_INS)?.let { line ->
            job(Part.SWITCH_INS, "switch", line.substringBefore(" · "), "", { it.id == "wideguard" || it.id in REDIRECT_MOVES })
        }
        // Offense holes.
        val holes = score.parts.firstOrNull { it.part == Part.COVERAGE }?.reasons.orEmpty()
            .filter { it.key.startsWith("gap:") || it.key.startsWith("resisted:") }.mapNotNull { it.key.split(':').getOrNull(1) }.filter { it in ALL_TYPES }
        if (holes.isNotEmpty()) {
            val was = part(quick, Part.COVERAGE)
            val title = if (holes.size == 1) "Offense hole: ${holes[0]}" else "Offense holes: ${holes.take(3).joinToString(", ")}${if (holes.size > 3) " +${holes.size - 3}" else ""}"
            fun hits(m: Move, i: Int) = holes.filter { h -> b.mult(AbilityEffects.typeAfterAbility(members[i]?.ability, m), listOf(h)) > 1.0 }
            add(Gap("offense", title, b.scorer.max(Part.COVERAGE) - was, fixed = { e -> part(e.score, Part.COVERAGE) > was + 1e-9 },
                moveFits = { i, m -> m.category != "Status" && hits(m, i).isNotEmpty() },
                moveWhy = { i, m -> "hits ${hits(m, i).take(2).joinToString(" and ")} super effectively" }))
        }
        // Answer for everything (guided spec G3): the most used foes no member hits super effectively or 2HKOs. One move that hits it
        // super effectively (learnable, on its side, keeping Protect, its job moves and its STAB) or a swap closes it, and may cost up to
        // [OPTION_SLACK], as Improve's options that answer a top threat do. The one-move fixes follow Improve's rules ([answerMoveOptions]):
        // the calc must call it an answer (ability and accuracy counted), it goes in the member's least valued place that is not a key
        // move ([answerPlace]), it is never a second attack of a type the set already has ([repeatsType]), and the answers rank by
        // fewest expected uses to KO, then damage × accuracy ([ANSWER_ORDER]).
        val model = switchInModel(b)
        val places = HashMap<Int, Int?>()
        answerGaps(b, ms).take(ANSWER_GAPS).forEach { ag ->
            val foe = ag.foe
            add(Gap("hit:${foe.id}", answerGapLine(ag), ANSWER_SEVERITY + ag.weight, fixed = { e -> answers(model, e.members, foe) },
                moveFits = { i, m -> members[i]?.let { mm -> moveAnswer(model, mm, foe, m) } != null },
                placeFits = { i, m, p ->
                    val mm = members[i]!!
                    places.getOrPut(i) { answerPlace(b, ms, team[i], mm) } == p && !repeatsType(data, mm, team[i], p, m)
                },
                moveFirst = { i, next ->
                    val mv = next.moves.firstOrNull { it != null && it !in team[i].moves }?.let(data.movesById::get)
                    val hit = mv?.let { members[i]?.let { mm -> moveAnswer(model, mm, foe, it) } }
                    // Higher is better: fewer uses first, then damage × accuracy (as [ANSWER_ORDER]).
                    hit?.let { -1000.0 * (it.hits ?: 99) + it.percent * hitChance(it.move, it.member.ability) }
                },
                moveWhy = { i, m -> members[i]?.let { mm -> moveAnswer(model, mm, foe, m) }?.let { answerAddsLine(foe, it) } ?: "hits ${foe.name} super effectively" },
                minGain = -OPTION_SLACK, keepKeyMoves = true,
                swapKeep = { _, m -> answerHit(model, m, foe) != null },
                explain = { g -> answerWhy(data, team, ag, g.fitting) }))
        }
        // Speed-plan problems: a clash is one member's gap; members not slowed for the plan share one.
        filled.forEach { i ->
            val m = members[i]!!
            val clash = clashOf(ms, m) ?: return@forEach
            add(Gap("plan:$i", "${m.name}: ${clash.text.replaceFirstChar(Char::lowercase)}", CLASH_SEVERITY, slots = setOf(i), natures = true,
                items = { j -> listOf(IRON_BALL).filter { clash.key == "fit:toofast" && j == i } },
                fixed = { e ->
                    val s = e.slots[i]
                    val nm = e.members.firstOrNull { it.slot == s }
                    nm == null || s.speciesId != team[i].speciesId || clashOf(e.members, nm) == null
                }))
        }
        val unslowed = filled.filter { i -> rules[i]?.speedOk(team[i].nature, team[i].sp, team[i].moves.filterNotNull()) == false && clashOf(ms, members[i]!!) == null }
        if (unslowed.isNotEmpty()) {
            val names = unslowed.take(2).joinToString(", ") { members[it]!!.name } + if (unslowed.size > 2) " +${unslowed.size - 2}" else ""
            val lead = if (rules[unslowed[0]]!!.trickRoomMember) "Not slowed for Trick Room" else "Slowed on a fast team"
            fun count(slots: List<TeamSlot>) = unslowed.count { i -> slots[i].speciesId == team[i].speciesId && rules[i]?.speedOk(slots[i].nature, slots[i].sp, slots[i].moves.filterNotNull()) == false }
            add(Gap("unslowed", "$lead: $names", UNSLOWED_SEVERITY + 0.5 * (unslowed.size - 1), slots = unslowed.toSet(), natures = true,
                minGain = -1e-9, swaps = false, fixed = { e -> count(e.slots) < unslowed.size }))
        }
    }

    /** The first warning [pickFit] gives [m] among the rest of [mm]: too fast for Trick Room, slow for a fast team, a weather fight. */
    fun clashOf(mm: List<Member>, m: Member) = pickFit(data, mm.filter { it !== m }, m).notes.firstOrNull { it.key in PLAN_CLASHES }

    /** The candidate changes for [g] that are not swaps: (kind, slot, new slot, why), moves already cut to the best few. */
    fun candidates(g: Gap): List<Option> {
        val out = ArrayList<Option>()
        fun allowed(i: Int) = g.slots == null || i in g.slots
        fun ruleOk(i: Int, s: TeamSlot) = guard?.allows(with(i, s)) != false && !b.bans.adds(team[i], s) && noNewProblem(data, team[i], s) && rules[i]?.let { r -> r.problems(team[i]).containsAll(r.problems(s)) } ?: true && !losesCore(i, s) && oddChange(b, team, with(i, s), i) == null
        g.moveFits?.let { fits ->
            val moves = ArrayList<Pair<Option, Double>>()
            for (i in filled) {
                if (!allowed(i)) continue
                val r = rules[i] ?: continue
                val s = team[i]
                val species = data.speciesById[s.speciesId] ?: continue
                val needs = b.builds.needs(ms.filter { it !== members[i] })
                // A move on the set's own side: a special set (Timid Draco Meteor, Hurricane) gets no physical attack, and the other way.
                // Fake Out fits any set ([FitRules.onSide]): its flinch is the point, not its damage.
                val kinds = s.moves.mapNotNull { id -> id?.let(data.movesById::get)?.category?.takeIf { it != "Status" } }.toSet()
                val pool = b.builds.learnable(species).filter {
                    it.id !in s.moves && worthTrying(b, ms, s, it.id) && r.moveAllowed(it) && fits(i, it) && (it.category == "Status" || it.id == FAKE_OUT || kinds.size != 1 || it.category in kinds)
                }
                    .map { it to b.builds.valueOnSlot(s, it, needs) }.sortedByDescending { it.second }.take(MOVES_PER_MEMBER).map { it.first }
                for (m in pool) for (p in s.moves.indices) {
                    if (p in s.keep) continue
                    if (stapleMove(b, ms, s, members[i]!!, p)) continue
                    if (g.keepKeyMoves && keyMove(data, members[i]!!, s, p)) continue
                    if (g.placeFits?.invoke(i, m, p) == false) continue
                    val next = s.copy(moves = s.moves.toMutableList().also { it[p] = m.id })
                    if (!ruleOk(i, next) || improveClash(data, with(i, next), team) != null) continue
                    g.fitting += i
                    tick()
                    val rank = g.moveFirst?.invoke(i, next) ?: cheap(i, next)?.let { e ->
                        if (g.cheapFixed?.invoke(e) == false) null else cheapGain(i, e).takeIf { it > MIN_FIX_GAIN }
                    } ?: continue
                    moves += Option(FixKind.MOVE, i, next, moveWhy(g, i, m, p, next), "$i:${m.id}") to rank
                }
            }
            // One row per new move: the place it replaces is the one the cut ranks best.
            out += moves.sortedByDescending { it.second }.map { it.first }.distinctBy { it.tag }.take(FULL_MOVES_PER_GAP)
        }
        for (i in filled) {
            if (!allowed(i)) continue
            val s = team[i]
            val species = data.speciesById[s.speciesId] ?: continue
            // Abilities (a Mega's is fixed).
            if (battleSpecies(data, s)?.isMega != true) abilityIds(species).filter { it != s.ability && rules[i]?.abilityAllowed(it) != false }
                .map { a -> s.copy(ability = a) }.filter { guard?.allows(with(i, it)) != false }.forEach { out += Option(FixKind.ABILITY, i, it, "") }
            // Items: the gap's own (a resist berry, an Iron Ball), never a Mega Stone holder's, never one a teammate holds.
            if (s.item !in b.megaStones) {
                val held = team.filterIndexed { j, _ -> j != i }.mapNotNullTo(HashSet()) { it.item }
                g.items(i).filter { it != s.item && it !in held && it in data.itemsById }.forEach { item ->
                    val next = s.copy(item = item)
                    if (ruleOk(i, next)) out += Option(FixKind.ITEM, i, next, itemWhy(item))
                }
            }
            // Natures: the speed plan's, when speed decides the gap.
            if (g.natures) {
                val r = rules[i] ?: continue
                val form = battleSpecies(data, s) ?: continue
                planSets(b, r, form, s).filter { (it.nature != s.nature || it.sp != s.sp) && r.speedOk(it.nature, it.sp, s.moves.filterNotNull()) && ruleOk(i, it) }
                    .forEach { out += Option(FixKind.NATURE, i, it, if (r.trickRoomMember) "Trick Room: slower moves first" else "") }
            }
        }
        return out
    }

    class Option(val kind: FixKind, val slot: Int, val next: TeamSlot, val why: String, val tag: String? = null)

    /** [g]'s best fixes that are not swaps, best first; each must close or shrink the gap and raise the score. */
    fun ownFixes(g: Gap): List<Pair<Option, Double>> = candidates(g).mapNotNull { f ->
        val e = full(f.slot, f.next)
        val gain = e.score.total - quick.total
        if (gain <= g.minGain || !g.fixed(e)) null else f to gain
    }.distinctBy { it.first.slot to it.first.next }.let { gainOf(g, it) }

    /** Members a swap may take out: never the anchor, never one with kept moves. */
    val open = filled.filter { it != frozen && team[it].keep.isEmpty() && (guard == null || it !in guard.stay && guard.maxSwaps > 0) }

    /** How much the team score drops without member [i], cached: the cheapest cuts are swapped first. */
    private val worthCache = HashMap<Int, Double>()
    fun worth(i: Int) = worthCache.getOrPut(i) { tick(); contribution(b, team, i) }

    /** Partners for slot [i], cached: the generic ones (any gap), or [g]'s own ones for a member it is about ([Gap.swapKeep]). */
    private val partnerCache = HashMap<Pair<String, Int>, List<TeamSlot>>()
    fun partnersFor(g: Gap, i: Int): List<TeamSlot> {
        val keep = g.swapKeep?.takeIf { i in g.swapFrom }
        return partnerCache.getOrPut((if (keep == null) "" else g.key) to i) {
            partners(b, team, i, ::tick) { m -> keep?.invoke(i, m) ?: true }
        }
    }

    /** Members to swap out first: hardly ever brought, then the cheapest cut. */
    private val rare by lazy { swapFirst(b, team) }
    private fun byWorth(slots: List<Int>) = slots.sortedWith(compareBy({ it !in rare }, ::worth))

    /**
     * Swaps for [g] (the last resort), best first: for the rarely brought and the weakest members, the members [g] is about ([Gap.swapFrom]) or a speed-plan
     * problem's own member, cheapest cut first. A swap the cheap check already rules out is never scored in full.
     */
    fun swapFixes(g: Gap): List<Pair<Option, Double>> {
        if (!g.swaps) return emptyList()
        val from = if (g.slots != null) open.filter { it in g.slots } else (g.swapFrom.filter { it in open } + byWorth(open).take(SWAP_SLOTS)).distinct()
        return byWorth(from).flatMap { i -> partnersFor(g, i).mapNotNull { s -> swapOption(g, i, s) } }
            .sortedByDescending { it.second }.distinctBy { it.first.next.speciesId }.let { gainOf(g, it) }
    }

    /** Slot [i] as [s] costs the team its only Mega or the member its main same-type attack ([coreLoss]). */
    fun losesCore(i: Int, s: TeamSlot): Boolean = coreLoss(members[i] ?: return false, bare(s) ?: return false, filled.filter { it != i }.map { members[it]!! }) != null

    fun swapOption(g: Gap, i: Int, s: TeamSlot): Pair<Option, Double>? {
        if (improveClash(data, with(i, s), team) != null || losesCore(i, s) || guard?.allows(with(i, s)) == false) return null
        g.cheapFixed?.let { closes -> tick(); cheap(i, s)?.let { if (!closes(it)) return null } }
        val e = full(i, s)
        val gain = e.score.total - quick.total
        val why = if (g.key.startsWith("plan:")) "${displayName(data, s.speciesId!!)} fits your speed plan" else ""
        return if (gain <= g.minGain || !g.fixed(e)) null else Option(FixKind.SWAP, i, s, why) to gain
    }

    /**
     * What solves one problem of the team (owner 2027-01-01): [own]'s set changes that raise the grade, then, with [swaps], the swaps that do.
     * The members of [first] make room first, then the two the team misses least; [swapGap] is the problem for that order. A swap may cost up
     * to [MEND_SLACK] points, so the screen can say what the best one would cost. What was found before the time ran out counts.
     */
    private fun mend(own: Gap, first: List<Int>, budgetMs: Long, swaps: Boolean, checkCancel: () -> Unit, swapGap: (List<Int>) -> Gap): TypeMend {
        this.checkCancel = checkCancel
        val start = System.nanoTime()
        fun until(share: Double) { deadline = start + (budgetMs * share * 1_000_000).toLong() }
        fun <T> inTime(none: T, work: () -> T): T = try { work() } catch (_: GapTimeUp) { none }
        until(if (swaps) 0.25 else 1.0)
        val sets = inTime(emptyList()) { ownFixes(own).take(MEND_SETS).map { (o, gain) -> fix(own, o.kind, o.slot, o.next, o.why, gain) } }
        if (!swaps) return TypeMend(emptyList(), sets, null)
        // Each place on its own clock check: a slow one never costs the swaps already found.
        until(0.4)
        val leavers = first.filter { it in open }
        val order = inTime(leavers) { (byWorth(leavers) + byWorth(open - leavers.toSet()).take(SWAP_SLOTS)).distinct() }
        val gap = swapGap(order)
        val tried = ArrayList<Pair<Option, Double>>()
        until(0.75)
        inTime(Unit) { for (i in order) for (s in partnersFor(gap, i)) swapOption(gap, i, s)?.let { tried += it } }
        until(1.0)
        val best = ArrayList<GapFix>()
        inTime(Unit) {
            for ((o, _) in tried.sortedByDescending { it.second }.distinctBy { it.first.next.speciesId }.take(MEND_TRIES)) {
                val gain = after(o.slot, o.next).total - before
                if (gain > -MEND_SLACK) best += fix(gap, o.kind, o.slot, o.next, o.why, gain)
            }
        }
        return TypeMend(best.sortedByDescending { it.gain }, sets, order.firstOrNull())
    }

    /** What helps a full team against its shared weakness to [type]: resist berries and abilities, and swaps for a Pokémon that resists it or is immune. */
    @Synchronized
    fun weakness(type: String, budgetMs: Long, checkCancel: () -> Unit): TypeMend {
        val t = ALL_TYPES.indexOf(type)
        fun net(mm: List<Member>) = mm.count { it.takes[t] > 1.0 } - mm.count { it.takes[t] < 1.0 }
        val now = net(ms)
        val penalty = b.scorer.typePenalty(ms, t)
        val weak = filled.filter { members[it]!!.takes[t] > 1.0 }
        val own = Gap("weak:$type", type, 1.0, fixed = { e -> net(e.members) < now || b.scorer.typePenalty(e.members, t) < penalty }, slots = weak.toSet(),
            items = { i -> listOfNotNull(RESIST_BERRY[type]?.takeIf { (members[i]?.takes?.get(t) ?: 0.0) > 1.0 }) })
        return mend(own, weak, budgetMs, true, checkCancel) { order ->
            Gap("weak:$type", type, 1.0, fixed = { e -> net(e.members) < now }, minGain = -MEND_SLACK, swapFrom = order, swapKeep = { _, m -> m.takes[t] < 1.0 })
        }
    }

    /** What adds an answer to the top foe that battles as [formId]; null when it is not one of the top foes. */
    @Synchronized
    fun foe(formId: String, budgetMs: Long, swaps: Boolean, checkCancel: () -> Unit): TypeMend? {
        val k = b.threats.indexOfFirst { it.form.id == formId }.takeIf { it >= 0 } ?: return null
        val threat = b.threats[k]
        val hits = threat.damaging.map { AbilityEffects.typeAfterAbility(threat.ability, it) }
        val own = threatGap(k, "", 1.0,
            items = { i -> RESIST_BERRY.filterKeys { t -> t in hits && members[i]!!.takesFrom(t) > 1.0 }.values.toList() },
            placeFits = { i, m, p -> members[i]!!.let { mm -> !keyMove(data, mm, team[i], p) && !repeatsType(data, mm, team[i], p, m) } })
        return mend(own, own.swapFrom, budgetMs, swaps, checkCancel) { order ->
            Gap(own.key, "", 1.0, fixed = own.fixed, cheapFixed = null, minGain = -MEND_SLACK, swapFrom = order, swapKeep = own.swapKeep)
        }
    }

    /** What gives the team a super effective attack on [type]. */
    @Synchronized
    fun hole(type: String, budgetMs: Long, swaps: Boolean, checkCancel: () -> Unit): TypeMend {
        val t = ALL_TYPES.indexOf(type)
        fun hits(m: Move, i: Int) = b.mult(AbilityEffects.typeAfterAbility(members[i]?.ability, m), listOf(type)) > 1.0
        val covered: (Eval) -> Boolean = { e -> e.members.any { it.offense.isNotEmpty() && it.offense[t] > 1.0 } }
        val own = Gap("gap:$type", "", 1.0, fixed = covered, moveFits = { i, m -> m.category != "Status" && m.power > 0 && m.id !in SELF_KO_MOVES && hits(m, i) },
            moveFirst = { i, next -> cheap(i, next)?.let { cheapGain(i, it) } }, moveWhy = { _, m -> "${m.name} is super effective on $type" }, keepKeyMoves = true)
        return mend(own, emptyList(), budgetMs, swaps, checkCancel) { order ->
            Gap(own.key, "", 1.0, fixed = covered, minGain = -MEND_SLACK, swapFrom = order, swapKeep = { _, m -> m.offense.isNotEmpty() && m.offense[t] > 1.0 })
        }
    }

    /** What gives the team a way, or a better way, to move first. */
    @Synchronized
    fun speed(budgetMs: Long, swaps: Boolean, checkCancel: () -> Unit): TypeMend {
        val was = part(quick, Part.SPEED_CONTROL)
        val better: (Eval) -> Boolean = { e -> part(e.score, Part.SPEED_CONTROL) > was + 1e-9 }
        val own = Gap("speed", "", 1.0, fixed = better, moveFits = { _, m -> m.id in SPEED_CONTROL }, moveWhy = { _, m -> "adds ${m.name}" }, keepKeyMoves = true)
        return mend(own, emptyList(), budgetMs, swaps, checkCancel) { order ->
            Gap("speed", "", 1.0, fixed = better, minGain = -MEND_SLACK, swapFrom = order, swapKeep = { _, m -> m.speedSources.isNotEmpty() })
        }
    }

    /** "hits Fairy super effectively; Garchomp keeps its Ground and Dragon STAB": the gap's own words, then the STAB it keeps. */
    fun moveWhy(g: Gap, i: Int, m: Move, place: Int, next: TeamSlot): String {
        val head = g.moveWhy(i, m)
        val r = rules[i] ?: return head
        val ability = members[i]?.ability
        val types = battleSpecies(data, team[i])?.types.orEmpty()
        val after = next.moves.mapNotNull { it?.let(data.movesById::get) }.filter { r.isAttack(it) && r.stab(it) }.map { AbilityEffects.typeAfterAbility(ability, it) }.distinct()
        val kept = types.filter { it in after }
        val old = team[i].moves[place]?.let(data.movesById::get)
        val replacedStab = old != null && r.isAttack(old) && r.stab(old)
        return if (kept.isNotEmpty() && (replacedStab || kept.size == types.size)) "$head; ${battleName(data, team[i])} keeps its ${kept.joinToString(" and ")} STAB" else head
    }

    fun itemWhy(item: String): String = when {
        item == IRON_BALL -> "Iron Ball halves its Speed for Trick Room"
        RESIST_BERRY.containsValue(item) -> "${itemName(item)} softens one super-effective ${RESIST_BERRY.entries.first { it.value == item }.key} hit"
        else -> ""
    }

    /** A score reason that speaks to gap [key]: its own type, threat or job. */
    fun about(key: String, reason: String): Boolean = when {
        key == "offense" -> reason.startsWith("gap:") || reason.startsWith("resisted:")
        key.startsWith("plan:") -> reason.startsWith("speed:")
        else -> reason.startsWith("$key:")
    }

    /** The fix row: Improve team's [Change] for it, its line, and the why (the score's own reason about the gap when the gap has no words). */
    fun fix(g: Gap, kind: FixKind, i: Int, s: TeamSlot, why: String, gain: Double): GapFix {
        val old = team[i]
        val who = name(i)
        val afterScore = after(i, s)
        val reason = why.ifEmpty {
            val diff = diffReasons(score, afterScore, 8).filter { it.points > 0 }
            (diff.firstOrNull { about(g.key, it.key) } ?: diff.firstOrNull())?.text ?: "Raises the team score"
        }
        val change = when (kind) {
            FixKind.MOVE -> {
                val p = old.moves.indices.first { old.moves[it] != s.moves[it] }
                val id = s.moves[p]
                Change(i, ChangeKind.SET, who, moveName(old.moves[p]), moveName(id), reason) { it.copy(moves = it.moves.toMutableList().also { l -> l[p] = id }) }
            }
            FixKind.ITEM -> Change(i, ChangeKind.ITEM, who, itemName(old.item), itemName(s.item), reason) { it.copy(item = s.item) }
            FixKind.ABILITY -> Change(i, ChangeKind.SET, who, abilityName(old.ability), abilityName(s.ability), reason) { it.copy(ability = s.ability) }
            FixKind.NATURE, FixKind.POINTS -> {
                val same = old.nature == s.nature
                Change(i, ChangeKind.SET, who, natureWords(old, same), natureWords(s, same), reason) { it.copy(nature = s.nature, sp = s.sp) }
            }
            FixKind.SWAP -> Change(i, ChangeKind.SWAP, who, who, displayName(data, s.speciesId!!), reason) { s }
        }
        val line = if (kind == FixKind.SWAP) "${change.from} → ${change.to}" else "${change.who}: ${change.from} → ${change.to}"
        return GapFix(kind, line, reason, gain, change, swapIn = s.takeIf { kind == FixKind.SWAP }, grade = afterScore.grade)
    }

    /** "Modest", "Quiet, 0 Speed", or with [speed] the Speed points either way ("Modest, 32 Speed"), when only the points change. */
    fun natureWords(s: TeamSlot, speed: Boolean) = s.nature.displayName + when {
        speed -> ", ${s.sp.spe} Speed"
        s.sp.spe == 0 && s.nature.minus == Stat.SPE -> ", 0 Speed"
        else -> ""
    }

    /** Every big gap, most serious first: [found] shows the first [MAX_GAPS]; [cover] reads them all. */
    private val big: List<Gap> by lazy {
        if (filled.isEmpty()) emptyList() else gaps().filter { it.severity >= MIN_SEVERITY }.sortedByDescending { it.severity }
    }
    val found: List<Gap> by lazy { big.take(MAX_GAPS) }

    /** With an empty slot: what a new member could bring, from the big gaps. Weak types first, then jobs, then threats with no answer. */
    val cover: List<CoverNeed> by lazy {
        if (filled.size >= TEAM_SIZE) return@lazy emptyList()
        val types = big.filter { it.key.startsWith("weak:") }.map { val t = it.key.removePrefix("weak:"); CoverNeed(it.key, t, type = t) }
        val jobs = big.mapNotNull { g -> COVER_JOBS[g.key]?.let { CoverNeed(g.key, it) } }
        val threats = big.filter { it.key.startsWith("threat:") && it.title.startsWith(NO_ANSWER) }.map { CoverNeed(it.key, it.title.removePrefix(NO_ANSWER)) }
        (types + jobs + threats).take(MAX_COVER)
    }
    /** [orderRows] once they are done; null while no run had the time. */
    private var orders: List<TeamGap>? = null

    /** The Speed ties inside the team that matter ([ownOrder]), each with the score after its fix. */
    private fun orderRows(): List<TeamGap> =
        ownOrder(b, team).map { o ->
            val g = Gap("order:${o.first}:${o.second}", o.tie, ORDER_SEVERITY, fixed = { true }, swaps = false)
            val fix = o.fix?.let { f -> fix(g, FixKind.POINTS, f.slot, f.next, listOfNotNull("${o.why}. ${f.line}", f.cost).joinToString(". "), after(f.slot, f.next).total - before) }
            TeamGap(g.key, g.title, g.severity, listOfNotNull(fix), why = if (fix == null) "${o.why}. Both sets have kept moves, so neither is changed." else null)
        }

    private val fixes = HashMap<String, List<GapFix>>()
    /** A change shows once, under the most serious gap it fixes (its line kept): the next gap gets its own rows or none. */
    private val shown = HashMap<Pair<Int, TeamSlot>, String>()
    /** A gap's best fix that already shows under a more serious gap: its line. */
    private val shownAbove = HashMap<String, String>()
    private val ownDone = HashSet<String>()
    private val swapsDone = HashSet<String>()

    fun take(g: Gap, ranked: List<Pair<Option, Double>>, room: Int): List<GapFix> {
        ranked.firstOrNull { (f, _) -> (f.slot to f.next) in shown }?.let { (f, _) -> shownAbove.putIfAbsent(g.key, shown.getValue(f.slot to f.next)) }
        return ranked.filter { (f, _) -> (f.slot to f.next) !in shown }.take(room)
            .map { (f, gain) -> fix(g, f.kind, f.slot, f.next, f.why, gain).also { shown[f.slot to f.next] = it.line } }
    }

    /** "1 of 4": the points of the Switch-ins part, whose gap names only its worst attack. */
    private fun pointsOf(key: String): String? = if (key != "switch") null else "${part(score, Part.SWITCH_INS).roundToInt()} of ${b.scorer.max(Part.SWITCH_INS).roundToInt()}"

    private fun openOf(key: String): Int = if (key != "switch") 0 else score.parts.firstOrNull { it.part == Part.SWITCH_INS }?.reasons.orEmpty().count { it.points < 0 }

    /** No fix of its own: the one above that helps here too ("Baxcalibur → Tinkaton above also helps here."), else the gap's own words. */
    fun noFixWhy(g: Gap): String? = shownAbove[g.key]?.let { "$it above also helps here." } ?: g.explain(g)

    /**
     * One step within [budgetMs]: the own fixes of every gap not done yet, then with [swapsToo] the swaps where a gap has fewer than
     * [FIXES_PER_GAP]. Gaps are done in order, most serious first, and a gap's rows are set only once its step is complete, so a step
     * cut short by the clock or [checkCancel] leaves nothing half done: the next call does it again from the caches.
     */
    @Synchronized
    fun run(swapsToo: Boolean, budgetMs: Long, onStep: (done: Int, of: Int) -> Unit = { _, _ -> }, checkCancel: () -> Unit): GapReport {
        this.checkCancel = checkCancel
        // Each gap has two searches: its own fixes, then its swaps.
        fun step() = onStep(ownDone.size + swapsDone.size, 2 * found.size)
        deadline = System.nanoTime() + budgetMs.coerceAtLeast(0) * 1_000_000
        var timedOut = false
        try {
            step()
            // Own fixes for every gap first, so each gap has its rows even when the swaps run out of time.
            for (g in found) if (g.key !in ownDone) {
                fixes[g.key] = take(g, ownFixes(g), FIXES_PER_GAP)
                ownDone += g.key
                step()
            }
            if (orders == null) orders = orderRows()
            if (swapsToo) for (g in found) if (g.key !in swapsDone) {
                val have = fixes[g.key].orEmpty()
                if (have.size < FIXES_PER_GAP) fixes[g.key] = have + take(g, swapFixes(g), FIXES_PER_GAP - have.size)
                swapsDone += g.key
                step()
            }
        } catch (_: GapTimeUp) {
            timedOut = true
        }
        return GapReport(before, found.map { g ->
            val rows = fixes[g.key].orEmpty()
            val stage = when {
                g.key !in ownDone -> GapStage.OWN
                g.key in swapsDone || !g.swaps || rows.size >= FIXES_PER_GAP -> GapStage.DONE
                else -> GapStage.SWAPS
            }
            TeamGap(g.key, g.title, g.severity, rows, stage, if (stage == GapStage.DONE && rows.isEmpty()) noFixWhy(g) else null, shownAbove[g.key], pointsOf(g.key), openOf(g.key))
        }, timedOut, cover, score.grade, orders.orEmpty())
    }
}

/** "Garchomp", "Garchomp and Salamence", "Garchomp, Salamence and Regidrago" ([last]: "or" for a choice). */
internal fun wordList(items: List<String>, last: String = "and"): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " $last " + items.last()
}

/** "six" for a full team. */
private fun teamCount(n: Int) = listOf("zero", "one", "two", "three", "four", "five", "six").getOrElse(n) { n.toString() }

/**
 * Why a weak spot has no fix, in one sentence: who is weak, who resists it (or none) and the types that would take it, from the
 * type chart. "Garchomp, Salamence, Regidrago and Baxcalibur are weak to Dragon and none resists it; a Steel or Fairy type would take it."
 */
internal fun weakSpotWhy(b: DefaultTeamBrain, team: List<TeamSlot>, type: String): String {
    val t = ALL_TYPES.indexOf(type)
    val named = team.mapNotNull { s -> b.member(s)?.let { it.name to it.takes[t] } }
    val weak = named.filter { it.second > 1.0 }.map { it.first }
    val resist = named.filter { it.second < 1.0 }.map { it.first }
    val takers = ALL_TYPES.filter { b.mult(type, listOf(it)) < 1.0 }
    val verb = if (weak.size == 1) "is" else "are"
    val resists = when (resist.size) {
        0 -> "none resists it"
        1 -> "only ${resist[0]} resists it"
        else -> "only ${wordList(resist)} resist it"
    }
    val tail = if (takers.isEmpty()) "" else "; a ${wordList(takers, "or")} type would take it"
    return "${wordList(weak)} $verb weak to $type and $resists$tail."
}

/**
 * Why no fix brings one of [all] (minus the [blocked] ones) (Fake Out; Follow Me or Rage Powder), in one sentence: "None of your six learns Fake Out." only
 * when none of the team can learn it; else who could and that the change doesn't raise the team score ([fitting]: members with a legal
 * change), or that it doesn't fit their sets. Null when the moves are not in the data.
 */
internal fun learnsWhy(data: GameData, team: List<TeamSlot>, all: List<String>, fitting: Set<Int>, blocked: Set<String> = emptySet()): String? {
    val moveIds = all.filter { it !in blocked }
    if (moveIds.isEmpty()) return "${wordList(all.mapNotNull { data.movesById[it]?.name }).ifEmpty { return null }} ${if (all.size == 1) "is" else "are"} on your Don't suggest list."
    val moves = wordList(moveIds.mapNotNull { data.movesById[it]?.name }, "or").ifEmpty { return null }
    val filled = team.indices.filter { team[it].speciesId != null }
    val learners = filled.filter { i -> data.speciesById[team[i].speciesId]?.learnset?.let { l -> moveIds.any { it in l } } == true }
    fun names(l: List<Int>) = wordList(l.map { displayName(data, team[it].speciesId!!) })
    val tried = learners.filter { it in fitting }
    return when {
        learners.isEmpty() -> "None of your ${teamCount(filled.size)} learns $moves."
        tried.isNotEmpty() -> "${names(tried)} could learn $moves, but the change doesn't raise the team score."
        learners.size == 1 -> "${names(learners)} learns $moves, but it doesn't fit its set."
        else -> "${names(learners)} learn $moves, but it doesn't fit their sets."
    }
}

/** "None of your six can have Intimidate." when that is true; null otherwise (the general line). */
private fun intimidateWhy(data: GameData, team: List<TeamSlot>): String? {
    val filled = team.filter { it.speciesId != null }
    val any = filled.any { s -> data.speciesById[s.speciesId]?.let { "intimidate" in abilityIds(it) } == true }
    val name = data.abilitiesById["intimidate"]?.name ?: return null
    return if (any) null else "None of your ${teamCount(filled.size)} can have $name."
}
