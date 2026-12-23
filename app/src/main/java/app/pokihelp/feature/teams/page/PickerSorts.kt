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
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.TYPE_POINTS
import app.pokihelp.core.domain.brain.TeamScorer
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.partMax
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SPEED_CONTROL
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.diffReasons
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.matchSpecies
import app.pokihelp.feature.meta.liveHeaderLines
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.brainui.gainText
import java.util.Locale
import kotlin.math.sqrt

/** The picker's orders (team page spec 5). The last three are facts about what others play, never advice. */
enum class PickSort(val label: String, val detail: String) {
    FITS("Fits my team", "What your team still needs"),
    USED("Most used", "Share of ladder teams"), // the Smogon file's shares; live ranks say so ([detailFor])
    WITH_THESE("Most used with these", "Tournament teams that share Pokémon with yours"),
    WIN_RATE("Win rate", "Tournament teams that hold it"),
}

/** [PickSort.detail], except "Most used" on live ranks ([rankOnly]): those have no shares, only places. */
fun PickSort.detailFor(rankOnly: Boolean): String = if (this == PickSort.USED && rankOnly) LIVE_USED_DETAIL else detail

const val LIVE_USED_DETAIL = "Rank on the live ladder"

/** What one row shows in an order: the [value] column and up to two [notes] under the types. */
data class PickNumber(val value: String, val notes: List<Reason> = emptyList())

/** The Pokémon a slot may take: none that shares a dex number with one on the team, this slot's own included (Species Clause). */
fun pickable(roster: List<Species>, slots: List<TeamSlot>): List<Species> {
    val onTeam = slots.mapNotNullTo(HashSet()) { it.speciesId }
    val nums = roster.filter { it.id in onTeam }.mapTo(HashSet()) { it.num }
    return roster.filter { it.num !in nums }
}

/**
 * [pool] in the order of [numbers] (its keys, best first), then the ones it has nothing on, in their own order. [parsed] and
 * [mine] narrow it; a name that only matches as a typo comes last.
 */
fun pickRows(pool: List<Species>, numbers: Map<String, PickNumber>, parsed: ParsedQuery, types: Set<String>, mine: Set<String>?): List<Species> {
    val rank = numbers.keys.withIndex().associate { (i, id) -> id to i }
    val narrowed = pool.filter { it.types.containsAll(types) && (mine == null || it.id in mine) }.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
    return matchSpecies(narrowed, parsed).sortedBy { (_, r) -> if (isDirect(r)) 0 else r }.map { it.first }
}

/**
 * Every Pokémon that can fill slot [index], the one the team needs most first, with the points it adds and up to two plain reasons:
 * what it brings, then a cost (always, for a third shared weakness). Two corrections to the grade, so the order reads right to a
 * Doubles player: every extra shared weakness costs, also past the point where the grade's Type balance part is already at zero
 * (a third member weak to one type pays [THIRD_WEAK_COST] more, twice for 4×, and its notes say so), and Trick Room counts only
 * when the other five already have two slow Pokémon (the grade lets the setter itself be the second, and a fast team gains
 * nothing from it).
 * The order follows the points shown ([shownPoints]), so a row never sits above one that shows more (0.18.0). Only rows that
 * show the same points are ordered by more ([fitOrder]): being played (a Pokémon that fills a need gets up to half its points
 * again from its ladder [usage] share, 8 × the square root of the share) and variety (after two rows whose main reason is the
 * same need, each further one ranks 8 points lower per row already shown for it), then first forms before other forms of the
 * same Pokémon. [limit] works out only that many of My Pokémon and of the others, the likely best ones: about a tenth of the time.
 * CPU work: call it off the main thread.
 */
fun fitNumbers(
    brain: TeamBrain, slots: List<TeamSlot>, index: Int, limit: Int = Int.MAX_VALUE, usage: Map<String, Double> = emptyMap(), checkCancel: () -> Unit,
): Map<String, PickNumber> {
    val data = brain.context.data
    val open = slots.mapIndexed { i, s -> if (i == index) TeamSlot() else s } // a swap is judged by what the other five need
    val fill = brain.fillGaps(open, limit = limit, checkCancel = checkCancel)
    val before = brain.score(open)
    val others = open.mapNotNull { memberFacts(data, it) }
    val scorer = TeamScorer(data, brain.context.doubles, emptyList()) // only its type and speed rules are used
    val typeMax = partMax(Part.TYPE_BALANCE, brain.context.doubles, hasThreats = true)
    val slowOthers = others.count { it.slow }
    fun part(t: TeamScore, p: Part) = t.parts.firstOrNull { it.part == p }?.points ?: 0.0
    val rows = (fill.owned + fill.notOwned).mapNotNull { s ->
        checkCancel()
        val m = memberFacts(data, s.candidate.slot) ?: return@mapNotNull null
        val after = brain.score(open.mapIndexed { i, o -> if (i == index) s.candidate.slot else o })
        val typeCost = (scorer.typePenalty(others + m) - scorer.typePenalty(others)) * typeMax / TYPE_POINTS
        val trickRoomOnly = scorer.speedCredit(m, slowOthers + if (m.slow) 1 else 0)?.first?.trickRoom == true && slowOthers < 2
        val speed = part(after, Part.SPEED_CONTROL) - part(before, Part.SPEED_CONTROL)
        val sharedWeak = sharedWeakCost(m, others)
        val gain = s.gain - (part(after, Part.TYPE_BALANCE) - part(before, Part.TYPE_BALANCE)) - typeCost - sharedWeak - if (trickRoomOnly) speed else 0.0
        val brings = diffReasons(before, after, Int.MAX_VALUE).filter { it.points > 0 }.sortedByDescending { it.points }
            .mapNotNull { needMet(it, m, others, data) }
            .fold(emptyList<Reason>()) { kept, r -> if (kept.any { r.text.substringBefore(':') in it.text }) kept else kept + r } // one line per move
        val head = brings.ifEmpty { listOf(Reason("power", "Base stats ${m.form.baseStats.total}", 0.0, Tone.INFO)) }
        val reasons = (head.take(if (sharedWeak > 0) 1 else 2) + listOfNotNull(costOf(m, others))).take(2) // a third weakness always says so
        val proven = if (gain > 0) minOf(gain / 2, 8 * sqrt(usage[m.species.id] ?: 0.0)) else 0.0
        FitRow(m.species, gain, gain + proven, reasons)
    }
    return fitOrder(rows).associate { r -> r.species.id to PickNumber(gainText(r.gain), r.reasons) }
}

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

/** The points a row shows ([gainText]) as a number, so rows that read the same are equal: "+7.5" is 7.5, "−1" is −1. */
internal fun shownPoints(gain: Double): Double = gainText(gain).replace('−', '-').removePrefix("+").toDouble()

/** One "Fits my team" row: the [gain] it shows, the [rank] that breaks ties (gain plus the proven bonus) and its [reasons]. */
internal class FitRow(val species: Species, val gain: Double, val rank: Double, val reasons: List<Reason>) {
    /** The need its main reason fills: "speed" for any speed control, "weak:Ground", "fakeout"... */
    val need: String = reasons.first().key.split(':').let { p -> if (p[0] in SUBJECT_NEEDS) "${p[0]}:${p.getOrElse(1) { "" }}" else p[0] }
    val shown = shownPoints(gain)
}

/** Reasons whose subject is part of the need: another weakness or another threat is another need. */
private val SUBJECT_NEEDS = setOf("weak", "threat", "field", "gap")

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

/** The worst weakness [m] shares with at least two of [others]: "Weak to Ice, like 2 of yours". */
internal fun costOf(m: Member, others: List<Member>): Reason? = ALL_TYPES.indices
    .filter { t -> m.takes[t] > 1.0 }.map { t -> t to others.count { it.takes[t] > 1.0 } }.filter { it.second >= 2 }
    .maxByOrNull { it.second }?.let { (t, n) -> Reason("cost:${ALL_TYPES[t]}", "Weak to ${ALL_TYPES[t]}, like $n of yours", -1.0, Tone.WARN) }

/**
 * A gain the grade found, as what [m] brings to [others]: "Immune to Ground, which hits 2 of yours". Null when it is not worth a
 * line: a field nobody else uses, a gain the reason can't name.
 */
internal fun needMet(r: Reason, m: Member, others: List<Member>, data: GameData): Reason? {
    val parts = r.key.split(':')
    val subject = parts.getOrElse(1) { "" }
    fun move(ids: Collection<String>) = m.moves.firstOrNull { it.id in ids }?.name
    fun weakTo(t: Int) = others.count { it.takes[t] > 1.0 }
    val text = when (parts[0]) {
        "speed" -> (move(SPEED_CONTROL.keys) ?: if (m.scarf) data.itemsById["choicescarf"]?.name else null)?.let { "Brings speed control: $it" }
        "fakeout" -> "Brings Fake Out"
        "intimidate" -> "Brings Intimidate"
        "redirect" -> move(REDIRECT_MOVES)?.let { "Brings redirection: $it" }
        "spread" -> m.spreadMoves.firstOrNull()?.let { "${it.name}: your ${if (subject == "0") "first" else "second"} spread move" }
        "threat" -> data.speciesById[subject]?.let { if (parts.getOrNull(2) == "1") "A second answer to ${it.name}" else "Answers ${it.name}" }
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
        "gap" -> subject.takeIf { it in ALL_TYPES }?.let { "Hits $it super effectively" }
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

internal fun percent(share: Double): String = String.format(Locale.ROOT, "%.1f%%", share * 100)
