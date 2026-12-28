package app.pokihelp.feature.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.FoeSet
import app.pokihelp.core.domain.brain.setsLine
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.speed.Order
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.loses
import kotlin.math.floor

/** Who comes out ahead in one Vs the meta row (0.21 spec, Part 1 A). */
enum class Verdict { WIN, EVEN, LOSE }

/**
 * The row's verdict from the hits each side needs to KO ([CalcCell.ko]; no cell or no KO is never): fewer hits wins; equal hits
 * go to whoever moves first (a Speed tie is even); neither side KOing is even.
 */
internal fun matchupVerdict(row: MassRow): Verdict {
    val mine = row.myHit?.ko?.hits
    val theirs = row.theirHit?.ko?.hits
    return when {
        mine == null && theirs == null -> Verdict.EVEN
        theirs == null -> Verdict.WIN
        mine == null -> Verdict.LOSE
        mine < theirs -> Verdict.WIN
        mine > theirs -> Verdict.LOSE
        else -> when (row.speed.order) {
            Order.FIRST -> Verdict.WIN
            Order.LAST -> Verdict.LOSE
            Order.TIE -> Verdict.EVEN
        }
    }
}

/**
 * What the row's other common sets change: "Beats 72% of its sets · Loses to Choice Scarf (28% of sets)", from [rows], one per set of
 * [sets] in order. Null when they all give the same verdict or one is missing.
 */
internal fun rowSetsLine(data: GameData, rows: List<MassRow?>, sets: List<FoeSet>): String? {
    if (rows.size != sets.size || rows.any { it == null }) return null
    return setsLine(data, rows.map { verdictValue(it!!) }, sets, even = "Even with")
}

private fun verdictValue(row: MassRow): Double = when (matchupVerdict(row)) { Verdict.WIN -> 1.0; Verdict.EVEN -> 0.5; Verdict.LOSE -> 0.0 }

/**
 * The verdict over all of a threat's common sets, read as the team score reads them: a win when you beat three quarters of its sets, a
 * loss when you beat a quarter or less, else even. From [rows], one per set of [sets] in order; the usual set's own while one is missing.
 */
internal fun setsVerdict(rows: List<MassRow?>, sets: List<FoeSet>): Verdict {
    if (rows.size != sets.size || rows.any { it == null }) return matchupVerdict(rows.first()!!)
    val share = rows.indices.sumOf { verdictValue(rows[it]!!) * sets[it].share }
    return if (beats(share)) Verdict.WIN else if (loses(share)) Verdict.LOSE else Verdict.EVEN
}

/** How many rows have each verdict; every verdict is a key, 0 when none. [verdictOf]: over all of a threat's sets on the screen. */
internal fun verdictCounts(rows: List<MassRow>, verdictOf: (MassRow) -> Verdict = ::matchupVerdict): Map<Verdict, Int> {
    val by = rows.groupingBy(verdictOf).eachCount()
    return Verdict.entries.associateWith { by[it] ?: 0 }
}

/** The rows with [only]'s verdict, or all of them when [only] is null. */
internal fun filterByVerdict(rows: List<MassRow>, only: Verdict?, verdictOf: (MassRow) -> Verdict = ::matchupVerdict): List<MassRow> =
    if (only == null) rows else rows.filter { verdictOf(it) == only }

/** Usage order as given; "By trouble" puts losses first, then even, then wins, usage order kept within each. */
internal fun orderRows(rows: List<MassRow>, byTrouble: Boolean, verdictOf: (MassRow) -> Verdict = ::matchupVerdict): List<MassRow> =
    if (!byTrouble) rows else rows.sortedBy { TROUBLE.indexOf(verdictOf(it)) } // sortedBy is stable

private val TROUBLE = listOf(Verdict.LOSE, Verdict.EVEN, Verdict.WIN)

/** The summary card's title: "Pidgeot vs the top 10". */
internal fun vsTopTitle(name: String, top: Int): String = "$name vs the top $top"

/** Under a summary count: "Wins" / "Win", "Even", "Losses" / "Loss". */
internal fun verdictCountLabel(v: Verdict, n: Int): String = when (v) {
    Verdict.WIN -> if (n == 1) "Win" else "Wins"
    Verdict.EVEN -> "Even"
    Verdict.LOSE -> if (n == 1) "Loss" else "Losses"
}

/** A row's verdict tag. */
internal fun verdictTag(v: Verdict): String = when (v) {
    Verdict.WIN -> "Win"
    Verdict.EVEN -> "Even"
    Verdict.LOSE -> "Loss"
}

/** The filter chip while a count is tapped: "Wins only". */
internal fun verdictFilterLabel(v: Verdict): String = when (v) {
    Verdict.WIN -> "Wins only"
    Verdict.EVEN -> "Even only"
    Verdict.LOSE -> "Losses only"
}

/** The list when a tapped count has no rows (the counts changed under it): "No losses against these threats." */
internal fun noneOfVerdict(v: Verdict): String = when (v) {
    Verdict.WIN -> "No wins against these threats."
    Verdict.EVEN -> "No even matchups against these threats."
    Verdict.LOSE -> "No losses against these threats."
}

private fun hitsText(n: Int) = if (n == 1) "1 hit" else "$n hits"

/**
 * The KO in plain words: "KO in 2 hits" when guaranteed, "87.5% to KO in 1 hit" with a chance (percent as percentText, never
 * reading 100%), "No KO in 5 hits" when nothing KOs within the [maxHits] the calc counts.
 */
internal fun koWords(cell: CalcCell, maxHits: Int = MAX_HITS): String {
    val ko = cell.ko ?: return "No KO in ${hitsText(maxHits)}"
    return if (ko.chance >= 1.0) "KO in ${hitsText(ko.hits)}" else "${percentText(ko.chance.coerceAtMost(0.999))} to KO in ${hitsText(ko.hits)}"
}

/**
 * A row's short hit words, on the move line beside the range: "1 hit" / "2 hits" when guaranteed, "75.0% for 1 hit" with a
 * chance (percent as percentText, never reading 100%, as [koWords]), "5+ hits" when nothing KOs within the [maxHits] the calc
 * counts. TalkBack keeps the full [koWords] sentence.
 */
internal fun koShort(cell: CalcCell, maxHits: Int = MAX_HITS): String {
    val ko = cell.ko ?: return "$maxHits+ hits"
    return if (ko.chance >= 1.0) hitsText(ko.hits) else "${percentText(ko.chance.coerceAtMost(0.999))} for ${hitsText(ko.hits)}"
}

/** A row's damage range in whole numbers, each end rounded half up, with formatRange's en dash: "53–62%". The calc keeps tenths. */
internal fun rowRange(minPercent: Double, maxPercent: Double): String = "${halfUp(minPercent)}–${halfUp(maxPercent)}%"

private fun halfUp(p: Double): Long = floor(p + 0.5).toLong()

/**
 * The folded settings row of the answer card: "Top 10 · 1 spread · 4 attacks". Three spreads read "3 spreads", attacks left out
 * "3 of 4 attacks", a single one "1 attack" (no damaging move at all, "No attacks"). Each stat drop that is on is added in order:
 * " · Your Atk −1", " · Their Atk −1", " · Your SpA −1", " · Their SpA −1"; none on is the plain matchup and adds nothing.
 */
internal fun testAgainstSummary(
    top: Int, spreads: Int, enabledMoves: Int, totalMoves: Int,
    myAtkDrop: Boolean = false, theirAtkDrop: Boolean = false, mySpaDrop: Boolean = false, theirSpaDrop: Boolean = false,
): String {
    val spreadWords = if (spreads == 1) "1 spread" else "$spreads spreads"
    val moveWords = when {
        totalMoves <= 0 -> "No attacks"
        enabledMoves >= totalMoves -> if (totalMoves == 1) "1 attack" else "$totalMoves attacks"
        else -> "$enabledMoves of $totalMoves attacks"
    }
    val drops = listOf(myAtkDrop to "Your Atk −1", theirAtkDrop to "Their Atk −1", mySpaDrop to "Your SpA −1", theirSpaDrop to "Their SpA −1")
        .filter { it.first }.joinToString("") { " · ${it.second}" }
    return "Top $top · $spreadWords · $moveWords$drops"
}

/** [summary] for TalkBack: "Test against: Top 10, 1 spread, 4 attacks, Your Attack minus 1" (Atk, SpA and "−" in full words). */
internal fun testAgainstSpoken(summary: String): String = "Test against: " +
    summary.replace(" · ", ", ").replace("SpA −", "Special Attack minus ").replace("Atk −", "Attack minus ")

/** Who moves first, faster Speed first: "You move first · 153 vs 113", "They move first · 172 vs 153", "Speed tie · 153". */
internal fun speedWords(s: SpeedCompare): String = when (s.order) {
    Order.FIRST -> "You move first · ${s.mine} vs ${s.theirs}"
    Order.LAST -> "They move first · ${s.theirs} vs ${s.mine}"
    Order.TIE -> "Speed tie · ${s.mine}"
}

/** Why the "You" line has no move: the one enabled move by name ([oneMove]), else all of them. */
internal fun myNoHitWords(oneMove: String?): String = if (oneMove != null) "$oneMove can't hit it" else "Your moves can't hit it"

/** Why the "Them" line has no move. */
internal const val THEIR_NO_HIT = "No attack that hurts you"

/** The threat's set note folded to one line; "More" shows the whole [massThreatsNote]. */
internal const val VS_META_NOTE_SHORT = "Hits are against each threat's most common set."

/** One side of a row read aloud, saying whose HP the range is of: "You: Giga Impact, 45.2–53.1% of their HP, KO in 2 hits." */
internal fun spokenSide(who: String, move: String?, cell: CalcCell?, range: String?, noHit: String, ofWhom: String): String =
    if (cell == null || move == null || range == null) "$who: $noHit." else "$who: $move, $range of $ofWhom HP, ${koWords(cell)}."

/** "How to read this" (the sheet behind the answer card's "?"): a sample row's lines as the rows show them, each with what it means. */
internal val VS_META_GUIDE: List<Pair<String, String>> = listOf(
    "Win · Even · Loss" to "Who KOs first. Fewer hits wins; with equal hits, whoever moves first wins. The card's edge shows it in colour.",
    "You  Giga Impact  45–53% · 2 hits" to "Your best move, its damage in % of their HP, then how many of those hits it takes to KO them.",
    "Them  Earthquake  30–36% · 3 hits" to "Their best move into you, its damage in % of your HP, then the hits it takes to KO you.",
    "75.0% for 1 hit" to "When the KO isn't sure: the chance that many hits KO.",
    "$MAX_HITS+ hits" to "No KO within $MAX_HITS hits.",
    "You move first · 153 vs 113" to "Who moves first, then both Speed stats, faster first.",
    "Beats 72% of its sets" to "Shown when a common item changes the result. Win then means you beat three quarters of its sets or more, Loss a quarter or less. The moves and Speeds on the card are its most used set's.",
)
