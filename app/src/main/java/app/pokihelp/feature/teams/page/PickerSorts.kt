package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LiveSourceLines
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.usageWeight
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.ParsedQuery
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SPEED_CONTROL
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TAILWIND_FAST
import app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST
import app.pokihelp.core.domain.brain.TYPE_POINTS
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.TeamScorer
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.WEATHER_CANCEL_RANK
import app.pokihelp.core.domain.brain.WEATHER_FIGHT_RANK
import app.pokihelp.core.domain.brain.diffReasons
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.partMax
import app.pokihelp.core.domain.brain.pickFit
import app.pokihelp.core.domain.brain.speedPlan
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.matchSpecies
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.meta.liveHeaderLines
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.brainui.gainText
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/** The picker's orders (team page spec 5). The last three are facts about what others play, never advice. */
enum class PickSort(val label: String, val detail: String) {
    FITS("Fits my team", "What your team still needs"),
    USED("Most used", "Share of ladder teams"), // the Smogon file's shares; live ranks say so ([detailFor])
    WITH_THESE("Most used with these", "Tournament teams that share Pokémon with yours"),
    WIN_RATE("Win rate", "Tournament teams that hold it"),
    RANK("Rank", "Place on the ladder"),
    NAME("Name", "A to Z"),
}

/** [PickSort.detail], except "Most used" on live ranks ([rankOnly]): those have no shares, only places. */
fun PickSort.detailFor(rankOnly: Boolean): String = if (this == PickSort.USED && rankOnly) LIVE_USED_DETAIL else detail

const val LIVE_USED_DETAIL = "Rank on the live ladder"

/**
 * What one row shows in an order: the [value] column and up to three [notes] under the types. "Fits my team" also gives the
 * [parts] behind the value (its "Why +7.4" sheet), the other [forms] folded into the row ("+2 forms"), and on a folded form the
 * row it went [foldedInto].
 */
data class PickNumber(
    val value: String, val notes: List<Reason> = emptyList(), val parts: List<PartDelta> = emptyList(),
    val forms: List<String> = emptyList(), val foldedInto: String? = null,
    /** With more than one place free: who goes best with it. */
    val partner: PickPartner? = null,
)

/** The Pokémon a slot may take: none that shares a dex number with one on the team, this slot's own included (Species Clause). */
fun pickable(roster: List<Species>, slots: List<TeamSlot>): List<Species> {
    val onTeam = slots.mapNotNullTo(HashSet()) { it.speciesId }
    val nums = roster.filter { it.id in onTeam }.mapTo(HashSet()) { it.num }
    return roster.filter { it.num !in nums }
}

/**
 * [pool] in the order of [numbers] (its keys, best first), then the ones it has nothing on, in their own order. [parsed] and
 * [mine] (only those) or [notMine] (all but those) narrow it; a name that only matches as a typo comes last. A form folded into another row ([PickNumber.foldedInto]) is
 * left out while that row is in the list.
 */
fun pickRows(pool: List<Species>, numbers: Map<String, PickNumber>, parsed: ParsedQuery, types: Set<String>, mine: Set<String>?, notMine: Set<String>? = null): List<Species> {
    val rank = numbers.keys.withIndex().associate { (i, id) -> id to i }
    val narrowed = pool.filter { it.types.containsAll(types) && (mine == null || it.id in mine) && (notMine == null || it.id !in notMine) }.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
    val found = matchSpecies(narrowed, parsed).sortedBy { (_, r) -> if (isDirect(r)) 0 else r }.map { it.first }
    val ids = found.mapTo(HashSet()) { it.id }
    return found.filter { s -> numbers[s.id]?.foldedInto?.let { it in ids } != true }
}

/**
 * Every Pokémon that can fill slot [index], the one the team needs most first, with the points it adds, where they come from
 * ([PickNumber.parts], per part of the grade) and up to three plain reasons: the two strongest things it brings, then its worst
 * cost. The grade is read the way a Doubles player reads a team ("Fits my team" 2.0, spec 2026-12-24, see [FitContext.row]):
 * the speed plan of the other five decides which speed control counts, and how fast the Pokémon itself is; a switch-in for the
 * types that hit the team earns its keep, a third weak member costs [THIRD_WEAK_COST] (twice for 4×); a move that hits the
 * team's gaps is named, with a same-type move worth more.
 * The order follows the points shown ([shownPoints]), so a row never sits above one that shows more (0.18.0). Only rows that
 * show the same points are ordered by more ([fitOrder]): being played (a Pokémon that fills a need gets up to half its points
 * again from its ladder [usage] share, 8 × the square root of the share) and variety (after two rows whose main reason is the
 * same need, each further one ranks 8 points lower per row already shown for it). Forms of one Pokémon that read the same fold
 * into the best one ([foldForms]); folded rows come last and carry [PickNumber.foldedInto].
 * [limit] works out only that many of My Pokémon and of the others, the likely best ones: about a tenth of the time.
 * For a free place the number is the picker's own ([FitContext.row]). When [index] is filled, its Pokémon leaves, so the number is what
 * the grade does ([FitRow.replacing]), the same as every other swap in the app shows (owner 2027-01-01). Both sides are estimates ([TeamBrain.estimate]).
 * CPU work: call it off the main thread.
 */
fun fitNumbers(
    brain: TeamBrain, slots: List<TeamSlot>, index: Int, limit: Int = Int.MAX_VALUE, usage: Map<String, Double> = emptyMap(),
    teammates: Map<String, List<String>> = emptyMap(), checkCancel: () -> Unit,
): Map<String, PickNumber> {
    val data = brain.context.data
    val open = slots.mapIndexed { i, s -> if (i == index) TeamSlot() else s } // a swap is judged by what the other five need
    val fill = brain.fillGaps(open, limit = limit, checkCancel = checkCancel)
    val fit = FitContext(data, brain.context.doubles, open.mapNotNull { memberFacts(data, it) }, brain.estimate(open), teammates)
    val now = if (slots.getOrNull(index)?.speciesId == null) null else brain.estimate(slots)
    val rows = (fill.owned + fill.notOwned).mapNotNull { s ->
        checkCancel()
        val m = memberFacts(data, s.candidate.slot) ?: return@mapNotNull null
        val after = brain.estimate(open.mapIndexed { i, o -> if (i == index) s.candidate.slot else o })
        fit.row(m, after, usage[m.species.id] ?: 0.0).let { r -> if (now == null) r else r.replacing(now, after) }
    }
    val folds = foldForms(rows)
    val folded = rows.filter { it.species.id in folds.into }.sortedWith(compareBy({ -it.shown }, { -it.rank }, { it.species.id }))
    val ordered = fitOrder(rows.filter { it.species.id !in folds.into })
    // With another place free, the first rows also say who would complete the team beside them.
    val pool = if (open.count { it.speciesId == null } < 2 || fit.others.isEmpty()) emptyList() else ordered.take(PARTNER_POOL)
    val partners = if (pool.isEmpty()) emptyMap() else ordered.take(PARTNERED).associate { r -> checkCancel(); r.species.id to partnerFor(r, pool, fit.others, data, fit.coverageMax) }
    return (ordered + folded).associate { r ->
        r.species.id to PickNumber(gainText(r.gain), r.reasons, r.parts, folds.forms[r.species.id].orEmpty(), folds.into[r.species.id], partners[r.species.id])
    }
}

/** What a Trick Room costs a pick when the other five are too fast to use it. */
private const val WASTED_TRICK_ROOM = 1.0
private const val TRICK_ROOM_NAME = "Trick Room"

/**
 * What "Fits my team" knows about the other five ([others]) before a candidate is tried: their grade [before], their speed [plan],
 * and the grade rules it reads. [row] turns one candidate's grade into its row.
 */
internal class FitContext(
    private val data: GameData, private val doubles: Boolean, val others: List<Member>, private val before: TeamScore,
    private val teammates: Map<String, List<String>> = emptyMap(),
) {
    private val scorer = TeamScorer(data, doubles, emptyList()) // only its type and speed rules are used
    private val typeMax = partMax(Part.TYPE_BALANCE, doubles, hasThreats = true)
    private val typeBefore = scorer.typePenalty(others)
    val plan = speedPlan(others)
    private val slowOthers = others.count { it.slow }
    private val stacked = stackedTypes(others)
    val coverageMax = before.max(Part.COVERAGE)

    /**
     * [m]'s row from the grade with it ([after]). Each part's points are the grade's change, except three, read for the picker:
     * - Type balance: the change past the grade's floor, less [sharedWeakCost], plus [switchIn], plus what it does to the weaknesses nobody can switch into ([bareGain]).
     * - Speed control: by [plan] ([speedFit]); with no plan, Trick Room counts only when the other five already have two slow
     *   Pokémon (the grade lets the setter itself be the second, and on a fast team the move is a wasted slot: [WASTED_TRICK_ROOM]).
     * - Coverage: each gap it fills is worth [GAP_POINTS] times its weight ([gapHits]) instead of the grade's share.
     * [share]: its ladder usage share, for the tie-break.
     */
    fun row(m: Member, after: TeamScore, share: Double): FitRow {
        val delta = Part.entries.associateWithTo(LinkedHashMap()) { after.points(it) - before.points(it) }
        val sharedWeak = sharedWeakCost(m, others)
        val switch = switchIn(m, others)
        delta[Part.TYPE_BALANCE] = -(scorer.typePenalty(others + m) - typeBefore) * typeMax / TYPE_POINTS - sharedWeak + switch.first + bareGain(m, others)
        val speed = if (plan == SpeedPlan.NONE) null else speedFit(m, others, plan, scorer, before.max(Part.SPEED_CONTROL))
        if (speed != null) delta[Part.SPEED_CONTROL] = speed.points
        val wasted = speed == null && slowOthers < 2 && scorer.speedCredit(m, slowOthers + if (m.slow) 1 else 0)?.first?.trickRoom == true
        if (wasted) delta[Part.SPEED_CONTROL] = -WASTED_TRICK_ROOM
        val gaps = gapHits(m, others, data, coverageMax)
        delta[Part.COVERAGE] = (delta[Part.COVERAGE] ?: 0.0) - gaps.gradeShare + gaps.points
        val gain = delta.values.sum()

        val brings = diffReasons(before, after, Int.MAX_VALUE).filter { it.points > 0 && keepGradeLine(it.key) }.sortedByDescending { it.points }
            .mapNotNull { needMet(it, m, others, data) }.filter { !(wasted && it.text.endsWith(TRICK_ROOM_NAME)) }
            .fold(emptyList<Reason>()) { kept, r -> if (kept.any { r.text.substringBefore(':') in it.text }) kept else kept + r } // one line per move
        val mates = teammateReason(m)
        // What it takes that nobody did, and what it hits, in one line; alone, each keeps its own words.
        val takes = newlyTaken(m, others)
        val fills = if (takes.isEmpty()) null else Reason("take:${takes[0]}", fillsLine(m, others)!!, bareGain(m, others).coerceAtLeast(0.0) + gaps.points + takes.size, Tone.GOOD)
        // Its reasons stay in the grade's own words where the line above does not say them.
        val known = brings.filter { r -> fills == null || takes.none { it in r.text } }
        val good = (known + speed?.good.orEmpty() + listOfNotNull(switch.second, fills ?: gaps.reason)).sortedByDescending { it.points } +
            listOfNotNull(guardReason(data, m, doubles), mates?.second) // lowest priority
        val head = good.ifEmpty { listOf(Reason("power", "Base stats ${m.form.baseStats.total}", 0.0, Tone.INFO)) }
        // Cloud Nine on a weather team, or a weather setter that fights the team's own (owner 2026-12-25): a warning and a lower place.
        val weather = pickFit(data, others, m, plan).notes.firstOrNull { it.key in WEATHER_FIT_KEYS }
        val weatherRank = if (weather == null) 0.0 else if (weather.key == "fit:negate") WEATHER_CANCEL_RANK else WEATHER_FIGHT_RANK
        val warn = listOfNotNull(bareWarning(m, others), costOf(m, others), speed?.warn, weather?.copy(points = weatherRank)).minByOrNull { it.points }
        val proven = if (gain > 0) minOf(gain / 2, 8 * sqrt(share)) else 0.0
        val parts = delta.filterValues { abs(it) > 1e-9 }.entries.sortedByDescending { abs(it.value) }.map { PartDelta(it.key, it.value) }
        return FitRow(m.species, gain, gain + proven + (mates?.first ?: 0.0) + weatherRank, head.take(2) + listOfNotNull(warn), parts, m.form.isMega, m)
    }

    /** Often teamed with the team's Pokémon, by the Smogon file: a rank bonus (not shown points) and its reason; null with no data. */
    private fun teammateReason(m: Member): Pair<Double, Reason>? {
        if (teammates.isEmpty()) return null
        val pairs = teammatePairs(m.species.id, others.map { it.species.id }, teammates)
        if (pairs.isEmpty()) return null
        val names = pairs.map { id -> data.speciesById[id]?.let(::displayName) ?: id }
        val bonus = minOf(1.0, TEAMMATE_BONUS * pairs.size)
        return bonus to Reason("mates:${pairs.joinToString(",")}", "Often teamed with ${nameList(names)}", bonus, Tone.GOOD)
    }

    /** A grade line the picker words itself is left out: speed under a plan, a switch-in type, coverage gaps. */
    private fun keepGradeLine(key: String): Boolean {
        val p = key.split(':')
        return when (p[0]) {
            "speed" -> plan == SpeedPlan.NONE
            "weak" -> ALL_TYPES.indexOf(p.getOrElse(1) { "" }) !in stacked
            "gap", "resisted" -> false
            else -> true
        }
    }
}

/** The weather notes of [pickFit] the picker shows as its warning. */
private val WEATHER_FIT_KEYS = setOf("fit:negate", "fit:negated", "fit:weather")

/** Rank bonus per teammate pair in the Smogon teammates lists. */
private const val TEAMMATE_BONUS = 0.5

/** The team's species that [candidate] is often teamed with, either way round: [teammates] lists species ids to their usual partners. */
internal fun teammatePairs(candidate: String, team: List<String>, teammates: Map<String, List<String>>): List<String> =
    team.filter { t -> t in teammates[candidate].orEmpty() || candidate in teammates[t].orEmpty() }.distinct()

/** The species-to-teammates map of [format] (Smogon usage file); empty when there is none or it lists none. Mega entries fold into their base. */
fun usageTeammates(format: UsageFormat?): Map<String, List<String>> =
    format?.pokemon.orEmpty().groupBy { it.base ?: it.id }.mapValues { (_, f) -> f.flatMap { m -> m.teammates.map { it.id } }.distinct() }.filterValues { it.isNotEmpty() }

private fun TeamScore.points(p: Part): Double = parts.firstOrNull { it.part == p }?.points ?: 0.0
private fun TeamScore.max(p: Part): Double = parts.firstOrNull { it.part == p }?.max ?: 0.0

/** One line of a row's "Why +7.4" sheet: a part of the grade and what the Pokémon changes in it. */
data class PartDelta(val part: Part, val points: Double)

/**
 * Types that hit the team hard: 2 or more of [others] weak to it, or one of them 4× weak. A Pokémon that takes them is a
 * switch-in ([switchIn]); one also weak to them says so ([costOf]).
 */
internal fun stackedTypes(others: List<Member>): List<Int> =
    ALL_TYPES.indices.filter { t -> others.count { it.takes[t] > 1.0 } >= 2 || others.any { it.takes[t] >= 4.0 } }

/** How well a Pokémon taking [x] answers the type, as the grade counts it ([TeamScorer.typeNet]): immune 1, 4× resist 0.75, resist 0.5. */
private fun answerWeight(x: Double): Double = when {
    x == 0.0 -> 1.0
    x <= 0.25 -> 0.75
    x < 1.0 -> 0.5
    else -> 0.0
}

/**
 * What [m] earns as a switch-in for [others]: for each [stackedTypes] type it resists or is immune to (ability immunities count,
 * as in [Member.takes]), [SWITCH_IN_POINTS] × its answer weight × the members weak to it. The line names the top two types and
 * the members helped: "Takes Fire and Ground for 3 of your team". Nothing when it takes none of them.
 */
internal fun switchIn(m: Member, others: List<Member>): Pair<Double, Reason?> {
    val taken = stackedTypes(others).mapNotNull { t ->
        val a = answerWeight(m.takes[t])
        if (a == 0.0) null else Triple(t, a, others.filter { it.takes[t] > 1.0 })
    }
    if (taken.isEmpty()) return 0.0 to null
    val credit = SWITCH_IN_POINTS * taken.sumOf { (_, a, weak) -> a * weak.size }
    val top = taken.sortedWith(compareBy({ -it.second * it.third.size }, { it.first })).take(2).map { ALL_TYPES[it.first] }
    val helped = taken.flatMap { it.third }.distinct().size
    return credit to Reason("weak:${top[0]}:switch", "Takes ${top.joinToString(" and ")} for $helped of your team", credit, Tone.GOOD)
}

/** A [gapHits] answer: the picker's [points] for the gaps filled, the grade's own [gradeShare] for them, and its line. */
internal class GapHits(val points: Double, val gradeShare: Double, val reason: Reason?) {
    companion object { val NONE = GapHits(0.0, 0.0, null) }
}

/**
 * The team's gaps (types nothing in [others] hits super-effectively) that [m]'s moves hit super-effectively. Each is worth
 * [GAP_POINTS] × [STAB_GAP] when one of its same-type moves does it, else × [COVERAGE_GAP]; [GapHits.gradeShare] is what the
 * grade's Coverage part ([coverageMax]) gave for the same types, which these points replace. The line names them, same-type
 * first: "Hits Electric and Flying, your two gaps". Nothing while the others have no damaging move (every type would be a gap).
 */
internal fun gapHits(m: Member, others: List<Member>, data: GameData, coverageMax: Double): GapHits {
    val attackers = others.filter { it.offense.isNotEmpty() }
    if (attackers.isEmpty() || m.offense.isEmpty()) return GapHits.NONE
    val hit = ALL_TYPES.indices.mapNotNull { t ->
        val best = attackers.maxOf { it.offense[t] }
        if (best > 1.0 || m.offense[t] <= 1.0) return@mapNotNull null
        val stab = m.coverage.any { it.type in m.types && multiplier(data.typeChart, it.type, listOf(ALL_TYPES[t])) > 1.0 }
        Triple(t, if (stab) STAB_GAP else COVERAGE_GAP, coverageMax / ALL_TYPES.size * (if (best >= 1.0) 0.5 else 1.0))
    }.sortedWith(compareBy({ -it.second }, { it.first }))
    if (hit.isEmpty()) return GapHits.NONE
    val points = GAP_POINTS * hit.sumOf { it.second }
    val names = hit.map { ALL_TYPES[it.first] }
    val text = when (names.size) {
        1 -> "Hits ${names[0]}, your gap"
        2 -> "Hits ${names[0]} and ${names[1]}, your two gaps"
        else -> "Hits ${names[0]}, ${names[1]} and ${names.size - 2} more of your gaps"
    }
    return GapHits(points, hit.sumOf { it.third }, Reason("gap:${names[0]}", text, points, Tone.GOOD))
}

/** A [speedFit] answer: Speed control [points], the [good] lines and a [warn]ing. */
internal class SpeedFit(val points: Double, val good: List<Reason>, val warn: Reason?)

/**
 * What [m] brings to the speed [plan] of [others] (not [SpeedPlan.NONE]): the sources that help the plan, read by the grade's rule
 * ([TeamScorer.speedScore]), so a second setter is the backup and Icy Wind earns nothing under Trick Room; plus a speed fit worth
 * [SPEED_FIT_SHARE] of the part's [max]: base Speed up to [SLOW_BASE_SPEED] under Trick Room, from [TAILWIND_FAST] under Tailwind.
 * From [TRICK_ROOM_TOO_FAST] under Trick Room, or with Trick Room under Tailwind, it gets a warning and no credit.
 */
internal fun speedFit(m: Member, others: List<Member>, plan: SpeedPlan, scorer: TeamScorer, max: Double): SpeedFit {
    val fit = SPEED_FIT_SHARE * max
    val sources = max * (scorer.speedScore(others + m, plan) - scorer.speedScore(others, plan))
    val spe = m.planSpeed // an Iron Ball halves it
    val good = ArrayList<Reason>(2)
    var points = sources
    var warn: Reason? = null
    when (plan) {
        SpeedPlan.TRICK_ROOM -> {
            if (sources > 0) good += Reason("speed:backup", "Backup Trick Room", sources, Tone.GOOD)
            val ball = m.ironBall && m.form.baseStats.spe > SLOW_BASE_SPEED
            if (spe <= SLOW_BASE_SPEED) { points += fit; good += Reason("speed:slow", if (ball) "Iron Ball halves its Speed for Trick Room" else "Slow: moves first under Trick Room", fit, Tone.GOOD) }
            else if (spe >= TRICK_ROOM_TOO_FAST) warn = Reason("speed:toofast", "Too fast for Trick Room", -fit, Tone.WARN)
        }
        SpeedPlan.TAILWIND, SpeedPlan.FAST -> {
            if (sources > 0) good += if (Role.TAILWIND in m.roles) Reason("speed:backup", "Backup Tailwind", sources, Tone.GOOD)
            else Reason("speed:more", "Brings speed control: ${scorer.speedCredit(m, 0, plan)?.first?.label}", sources, Tone.GOOD)
            if (spe >= TAILWIND_FAST) { points += fit; good += Reason("speed:fast", "Fast: makes the most of Tailwind", fit, Tone.GOOD) }
            if (Role.TRICK_ROOM in m.roles) warn = Reason("speed:clash", "Trick Room clashes with Tailwind", -fit, Tone.WARN)
        }
        SpeedPlan.NONE, SpeedPlan.DUAL -> {}
    }
    return SpeedFit(points, good, warn)
}

/** One switch-in answer per member helped: a Pokémon immune to a type that hits 3 of the team earns 3 points. */
internal const val SWITCH_IN_POINTS = 1.0

/** Points per gap a same-type move fills ([STAB_GAP]); a coverage move's ([COVERAGE_GAP]) are worth less. */
internal const val GAP_POINTS = 1.5
internal const val STAB_GAP = 1.0
internal const val COVERAGE_GAP = 0.6

/** The speed fit (slow under Trick Room, fast under Tailwind): a quarter of Speed control, what a backup setter adds to one. */
internal const val SPEED_FIT_SHARE = 0.25

/**
 * [rows] in the order "Fits my team" shows them: by the points they show ([shownPoints]); among rows that show the same, by
 * rank (points plus the proven bonus) less the variety cost ([varied]), then first forms before other forms, then by id.
 */
internal fun fitOrder(rows: List<FitRow>): List<FitRow> {
    val byRank = rows.sortedWith(compareBy({ -it.rank }, { it.species.id }))
    val seen = HashSet<Int>()
    val firstForms = byRank.filterTo(HashSet()) { seen.add(it.species.num) } // the best-ranked form of each dex number
    return varied(byRank, firstForms)
}

private const val PSYCHIC_SURGE = "psychicsurge"

/** Doubles: "Armor Tail: blocks foe Fake Out and priority for both" for a [PRIORITY_BLOCKERS] holder; null otherwise. */
internal fun guardReason(data: GameData, m: Member, doubles: Boolean): Reason? = m.ability?.takeIf { doubles && it in PRIORITY_BLOCKERS }?.let { id ->
    Reason("guard:$id", "${data.abilitiesById[id]?.name ?: id}: blocks foe Fake Out and priority for both", 0.0, Tone.GOOD)
}

/** The points a row shows ([gainText]) as a number, so rows that read the same are equal: "+7.5" is 7.5, "−1" is −1. */
internal fun shownPoints(gain: Double): Double = gainText(gain).replace('−', '-').removePrefix("+").toDouble()

/**
 * One "Fits my team" row: the [gain] it shows, the [rank] that breaks ties (gain plus the proven bonus), its [reasons], the
 * [parts] its gain comes from, and [mega] when its build is a Mega (a Mega never folds with a base form, [foldForms]).
 */
internal class FitRow(
    val species: Species, val gain: Double, val rank: Double, val reasons: List<Reason>, val parts: List<PartDelta> = emptyList(), val mega: Boolean = false,
    val member: Member? = null,
) {
    /** The need its main reason fills: "speed" for any speed control, "weak:Ground", "fakeout"... */
    val need: String = reasons.first().key.split(':').let { p -> if (p[0] in SUBJECT_NEEDS) "${p[0]}:${p.getOrElse(1) { "" }}" else p[0] }
    val shown = shownPoints(gain)

    /** The same row on a full team: its points are what the grade does when it takes the place, from [now] to [after], as for every other swap in the app. */
    fun replacing(now: TeamScore, after: TeamScore): FitRow {
        val real = after.total - now.total
        val delta = Part.entries.map { PartDelta(it, after.points(it) - now.points(it)) }.filter { abs(it.points) > 1e-9 }.sortedByDescending { abs(it.points) }
        return FitRow(species, real, real + (rank - gain), reasons, delta, mega, member)
    }
}

/** Folded forms: the other [forms] each kept row lists ("+2 forms"), and the row each folded form went [into]. */
internal class Folds(val forms: Map<String, List<String>>, val into: Map<String, String>)

/**
 * Forms of one Pokémon (same base species) whose reasons read the same fold into the best-scoring one (spec 2026-12-24): Tatsugiri,
 * -Droopy and -Stretchy take one row. A Mega build never folds with a base form: it is a different pick.
 */
internal fun foldForms(rows: List<FitRow>): Folds {
    val kept = HashMap<Triple<String, Boolean, List<String>>, FitRow>()
    val forms = HashMap<String, MutableList<String>>()
    val into = HashMap<String, String>()
    for (r in rows.sortedWith(compareBy({ -it.shown }, { -it.rank }, { it.species.id }))) {
        val first = kept.getOrPut(Triple(r.species.baseSpecies, r.mega, r.reasons.map { it.text })) { r }
        if (first !== r) { forms.getOrPut(first.species.id) { ArrayList() } += r.species.id; into[r.species.id] = first.species.id }
    }
    return Folds(forms, into)
}

/** Reasons whose subject is part of the need: another weakness or another threat is another need. */
private val SUBJECT_NEEDS = setOf("weak", "threat", "field", "gap", "take")

/**
 * [rows] picked one at a time by the points they show; among rows that show the same, by rank less the variety cost (a need
 * already shown twice costs 8 points per earlier pick that showed it), then [firstForms] before other forms.
 */
private fun varied(rows: List<FitRow>, firstForms: Set<FitRow>): List<FitRow> {
    val left = rows.toMutableList()
    val shown = HashMap<String, Int>()
    val out = ArrayList<FitRow>(rows.size)
    fun cost(r: FitRow) = (shown[r.need] ?: 0).let { n -> if (n >= 2) 8.0 * (n - 1) else 0.0 }
    while (left.isNotEmpty()) {
        val next = left.minWith(compareBy({ -it.shown }, { -(it.rank - cost(it)) }, { if (it in firstForms) 0 else 1 }, { it.species.id }))
        left.remove(next)
        out += next
        shown.merge(next.need, 1, Int::plus)
    }
    return out
}

/**
 * Ladder usage share (0..1) per team Pokémon; a Mega counts with the Pokémon that holds its stone: no team has both. Live ranks
 * have no shares, so each counts its [usageWeight] (1 / (rank + 1)): a prior for the order, never shown.
 */
fun usageShares(format: UsageFormat?): Map<String, Double> =
    format?.pokemon.orEmpty().groupBy { it.base ?: it.id }.mapValues { (_, forms) -> forms.sumOf { usageWeight(it, format) } }

/** Where the picker's "Used" order comes from, for its info sheet ([pickerUsedNote]). */
sealed interface UsedNote {
    /** Live ladder ranks: [text], then the exact credit (linked) and "Doubles · updated 22 Dec 2026" ([lines]). */
    data class Live(val text: String, val lines: LiveSourceLines) : UsedNote
    /** The usage file: "Share of Doubles ladder teams. Smogon, Nov 2026." */
    data class File(val text: String, val format: UsageFormat) : UsedNote
    data object Sample : UsedNote
    data class None(val text: String) : UsedNote
}

/** The "Used" order's source: live ranks when they are shown for the format, else the usage file under its own label and month. */
fun pickerUsedNote(sources: PickerSources): UsedNote {
    val formatName = if (sources.doubles) "Doubles" else "Singles"
    sources.live?.let { return UsedNote.Live("Ranked by the live $formatName ladder.", liveHeaderLines(it.updated, sources.doubles)) }
    val file = sources.usage
    val format = sources.usageFormat
    return when {
        file == null || format == null -> UsedNote.None("There are no usage numbers for $formatName yet.")
        file.label == SAMPLE_LABEL -> UsedNote.Sample
        else -> UsedNote.File("Share of $formatName ladder teams. ${file.label}, ${monthText(format.month)}.", format)
    }
}

/**
 * What a third weak member costs in the picker, per type, for a 2× weakness; a 4× one costs twice this. The grade's Type balance
 * part counts a third member weak to one type as one to three of its 24 penalty points (about 1 to 2 points of gain), but a
 * Doubles player reads three members weak to one type as a hole the opponent aims for, so the picker adds this on top.
 */
internal const val THIRD_WEAK_COST = 5.0

/**
 * What [m] costs for each type it would be at least the third member weak to, beside two or more of [others]: [THIRD_WEAK_COST]
 * for a 2× weakness, twice that for 4×. [costOf] names the worst one in the candidate's notes.
 */
internal fun sharedWeakCost(m: Member, others: List<Member>): Double = ALL_TYPES.indices
    .filter { t -> m.takes[t] > 1.0 && others.count { it.takes[t] > 1.0 } >= 2 }
    .sumOf { t -> if (m.takes[t] >= 4.0) 2 * THIRD_WEAK_COST else THIRD_WEAK_COST }

/**
 * The worst of [stackedTypes] that [m] is weak to too, most weak members first: "Also weak to Ground (4 of 6)", counting [m] in
 * both numbers. Its points are what it costs ([THIRD_WEAK_COST], twice for 4×), or 1 for a type only one member is 4× weak to.
 */
internal fun costOf(m: Member, others: List<Member>): Reason? = stackedTypes(others)
    .filter { t -> m.takes[t] > 1.0 }.map { t -> t to others.count { it.takes[t] > 1.0 } }
    .maxWithOrNull(compareBy({ it.second }, { m.takes[it.first] }))?.let { (t, n) ->
        val cost = if (n >= 2) (if (m.takes[t] >= 4.0) 2 * THIRD_WEAK_COST else THIRD_WEAK_COST) else 1.0
        Reason("cost:${ALL_TYPES[t]}", "Also weak to ${ALL_TYPES[t]} (${n + 1} of ${others.size + 1})", -cost, Tone.WARN)
    }

/**
 * A gain the grade found, as what [m] brings to [others]: "Immune to Ground, which hits 2 of yours". Null when it is not worth a
 * line: a field nobody else uses, a gain the reason can't name. Coverage gaps are named by [gapHits] instead.
 */
internal fun needMet(r: Reason, m: Member, others: List<Member>, data: GameData): Reason? {
    val parts = r.key.split(':')
    val subject = parts.getOrElse(1) { "" }
    fun move(ids: Collection<String>) = m.moves.firstOrNull { it.id in ids }?.name
    fun weakTo(t: Int) = others.count { it.takes[t] > 1.0 }
    val text = when (parts[0]) {
        "speed" -> (move(SPEED_CONTROL.keys) ?: if (m.scarf) data.itemsById["choicescarf"]?.name else null)?.let { "Brings speed control: $it" }
        // Psychic Terrain from your own Psychic Surge is up on turn 1: Fake Out then fails on grounded foes.
        "fakeout" -> if ((others + m).any { it.ability == PSYCHIC_SURGE }) "Brings Fake Out, but your Psychic Terrain stops it on grounded foes" else "Brings Fake Out"
        "intimidate" -> "Brings Intimidate"
        "redirect" -> move(REDIRECT_MOVES)?.let { "Brings redirection: $it" }
        "spread" -> m.spreadMoves.firstOrNull()?.let { "${it.name}: your ${if (subject == "0") "first" else "second"} spread move" }
        "threat" -> (r.text.removePrefix("New answer to ").takeIf { it != r.text } ?: data.speciesById[subject]?.let(::displayName))?.let { if (parts.getOrNull(2) == "1") "A second answer to $it" else "New answer to $it" }
        "weak" -> ALL_TYPES.indexOf(subject).takeIf { it >= 0 && weakTo(it) > 0 }?.let { t ->
            val hits = "which hits ${weakTo(t)} of yours"
            when {
                m.takes[t] == 0.0 -> "Immune to $subject, $hits"
                m.takes[t] < 1.0 -> "Resists $subject, $hits"
                else -> null
            }
        }
        "field" -> FieldKind.entries.firstOrNull { it.name == subject }?.let { f ->
            val gainers = others.filter { (it.uses[f] ?: 0.0) > 0 }
            when {
                f in m.sets -> gainers.takeIf { it.isNotEmpty() }?.let { g -> "Sets ${f.label} for ${g.joinToString(" and ") { it.name }}" }
                (m.uses[f] ?: 0.0) > 0 && others.any { f in it.sets } -> "Uses your ${f.label}"
                else -> null
            }
        }
        else -> null
    } ?: return null
    return r.copy(text = text, tone = Tone.GOOD)
}

/**
 * Ladder usage per team Pokémon, most used first. A Mega is counted with the Pokémon that holds its stone: no team has both.
 * Live ranks have no shares: each shows its best rank ("#3") instead.
 */
fun usedNumbers(format: UsageFormat?): Map<String, PickNumber> {
    if (format?.rankOnly == true) return format.pokemon.groupBy { it.base ?: it.id }.mapValues { (_, forms) -> forms.minOf { it.rank } }
        .entries.sortedWith(compareBy({ it.value }, { it.key })).associate { (id, rank) -> id to PickNumber("#$rank") }
    return usageShares(format).entries.sortedWith(compareBy({ -it.value }, { it.key })).associate { (id, share) -> id to PickNumber(percent(share)) }
}

/** Every ranked Pokémon by its place on the ladder ("Rank 4"); a Mega counts with the Pokémon that holds its stone. */
internal fun rankNumbers(format: UsageFormat?): Map<String, PickNumber> =
    format?.pokemon.orEmpty().groupBy { it.base ?: it.id }.mapValues { (_, forms) -> forms.minOf { it.rank } }
        .entries.sortedWith(compareBy({ it.value }, { it.key })).associate { (id, rank) -> id to PickNumber("Rank $rank") }

/** [roster] from A to Z, for the Name order. */
internal fun nameNumbers(roster: List<Species>): Map<String, PickNumber> = roster.sortedBy { displayName(it) }.associate { it.id to PickNumber("") }

/** "Rank 4 · 31.3%" for [id]: the place, and the share only where the numbers have one. Null when it isn't ranked. */
internal fun usageCaption(format: UsageFormat?, id: String): String? {
    val forms = format?.pokemon.orEmpty().filter { (it.base ?: it.id) == id }.ifEmpty { return null }
    val rank = "Rank ${forms.minOf { it.rank }}"
    return if (format!!.rankOnly) rank else "$rank · ${percent(forms.sumOf { usageWeight(it, format) })} · Smogon"
}

internal fun percent(share: Double): String = String.format(Locale.ROOT, "%.1f%%", share * 100)
