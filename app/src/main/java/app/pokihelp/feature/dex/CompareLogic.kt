package app.pokihelp.feature.dex

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.StatKind
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.speed.statRow

/** The two compared Pokémon: A is the first (top or left) side. */
enum class CompareSide { A, B }

/** One base stat (or the total when [stat] is null) for both sides. */
data class StatDiff(val stat: Stat?, val a: Int, val b: Int) {
    val diff: Int get() = a - b
    /** Null when equal. */
    val winner: CompareSide? get() = when { a > b -> CompareSide.A; b > a -> CompareSide.B; else -> null }
}

/** HP to Speed, then the base stat total. */
fun statDiffs(a: Species, b: Species): List<StatDiff> =
    Stat.entries.map { StatDiff(it, a.baseStats[it], b.baseStats[it]) } + StatDiff(null, a.baseStats.total, b.baseStats.total)

/** One level-50 Speed benchmark; [order] is from A's side (FIRST = A moves first). */
data class SpeedLine(val label: String, val a: Int, val b: Int, val order: Order)

enum class SpeedSummary { A_ALWAYS, B_ALWAYS, DEPENDS }

data class SpeedCompare(val lines: List<SpeedLine>, val summary: SpeedSummary)

/** Same benchmarks as Stat tiers: 0 SP neutral, 32 SP neutral, 32 SP with a +Speed nature. No items, boosts or Trick Room. */
fun speedCompare(a: Species, b: Species): SpeedCompare {
    val ra = statRow(a, StatKind.SPE).raw
    val rb = statRow(b, StatKind.SPE).raw
    val lines = listOf(
        SpeedLine("0 SP", ra.zero, rb.zero, orderOf(ra.zero, rb.zero, false)),
        SpeedLine("32 SP", ra.n32, rb.n32, orderOf(ra.n32, rb.n32, false)),
        SpeedLine("Max", ra.max, rb.max, orderOf(ra.max, rb.max, false)),
    )
    // "Always" means one side's slowest build still beats the other's fastest.
    val summary = when {
        ra.zero > rb.max -> SpeedSummary.A_ALWAYS
        rb.zero > ra.max -> SpeedSummary.B_ALWAYS
        else -> SpeedSummary.DEPENDS
    }
    return SpeedCompare(lines, summary)
}

data class MatchupRow(val type: String, val a: Double, val b: Double)

/** Types only (abilities are not applied). [rows] leaves out types that hit both sides for normal damage; [neutral] counts them. */
data class MatchupTable(val rows: List<MatchupRow>, val neutral: Int)

fun matchupTable(chart: TypeChart, a: Species, b: Species): MatchupTable {
    val all = ALL_TYPES.map { MatchupRow(it, multiplier(chart, it, a.types), multiplier(chart, it, b.types)) }
    val rows = all.filter { it.a != 1.0 || it.b != 1.0 }
    return MatchupTable(rows, all.size - rows.size)
}

/** ×2 -> ("×2", "Weak"); also ×1 "Neutral". */
fun matchupWord(m: Double): Pair<String, String> = when (m) {
    4.0 -> "×4" to "Weak"
    2.0 -> "×2" to "Weak"
    1.0 -> "×1" to "Neutral"
    0.5 -> "×½" to "Resists"
    0.25 -> "×¼" to "Resists"
    0.0 -> "×0" to "Immune"
    else -> throw IllegalArgumentException("Unsupported multiplier $m")
}

/** The picker's list: every Dex Pokémon but battle-only formes (Megas and upcoming stay), without [exclude]. */
fun compareRoster(data: GameData, exclude: String? = null): List<Species> =
    data.species.filter { !it.isBattleOnly && it.id != exclude }.sortedWith(compareBy({ it.num }, { it.name }))

/** "Garchomp moves first", "Speed tie". */
fun speedLineVerdict(line: SpeedLine, aName: String, bName: String): String = when (line.order) {
    Order.FIRST -> "$aName moves first"
    Order.LAST -> "$bName moves first"
    Order.TIE -> "Speed tie"
}

fun speedSummaryText(s: SpeedSummary, aName: String, bName: String): String = when (s) {
    SpeedSummary.A_ALWAYS -> "$aName is faster in every build."
    SpeedSummary.B_ALWAYS -> "$bName is faster in every build."
    SpeedSummary.DEPENDS -> "Who is faster depends on the build."
}
