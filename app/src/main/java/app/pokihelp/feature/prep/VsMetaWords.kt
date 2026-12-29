package app.pokihelp.feature.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.FoeSet
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.loses
import app.pokihelp.core.domain.brain.setsLine
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.speed.Order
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

/** A row's damage range in whole numbers, each end rounded half up, with formatRange's en dash: "53–62%". The calc keeps tenths. */
internal fun rowRange(minPercent: Double, maxPercent: Double): String = "${halfUp(minPercent)}–${halfUp(maxPercent)}%"

private fun halfUp(p: Double): Long = floor(p + 0.5).toLong()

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

/** One side of a row read aloud, saying whose HP the range is of: "You: Giga Impact, 45.2–53.1% of their HP, KO in 2 hits." */
internal fun spokenSide(who: String, move: String?, cell: CalcCell?, range: String?, noHit: String, ofWhom: String): String =
    if (cell == null || move == null || range == null) "$who: $noHit." else "$who: $move, $range of $ofWhom HP, ${koWords(cell)}."
