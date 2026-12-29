package app.pokihelp.feature.dex

import app.pokihelp.core.domain.inDex
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.SpeedNature
import app.pokihelp.feature.speed.StatKind
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.speed.statRow
import app.pokihelp.feature.speed.statValue
import app.pokihelp.feature.teams.abilityTypeModifier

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
    // "Always" means one side's slowest build (0 SP, -Speed nature) still beats the other's fastest; a tie there is not "always".
    val summary = when {
        slowest(a) > rb.max -> SpeedSummary.A_ALWAYS
        slowest(b) > ra.max -> SpeedSummary.B_ALWAYS
        else -> SpeedSummary.DEPENDS
    }
    return SpeedCompare(lines, summary)
}

private fun slowest(s: Species): Int = statValue(s.baseStats, StatKind.SPE, 0, SpeedNature.MINUS)

/**
 * The factor below 1 an ability puts on [type] hits, only when every ability [s] can have gives it (Levitate on Rotom-Wash),
 * so it holds whatever ability is chosen. Null otherwise (Bronzong: only one of its abilities is Levitate).
 */
fun sureAbilityFactor(s: Species, type: String): Double? = with(s.abilities) { listOfNotNull(slot0, slot1, hidden) }
    .map { abilityTypeModifier(it, type) }.distinct().singleOrNull()?.takeIf { it < 1.0 }

/** Damage taken from [type] by types, times [sureAbilityFactor]. */
fun damageTaken(chart: TypeChart, s: Species, type: String): Double = multiplier(chart, type, s.types) * (sureAbilityFactor(s, type) ?: 1.0)

/** The ability behind [sureAbilityFactor], by name ("Levitate"; "Volt Absorb or Lightning Rod" when they differ). */
fun sureAbilityName(data: GameData, s: Species, type: String): String? = sureAbilityFactor(s, type)?.let {
    with(s.abilities) { listOfNotNull(slot0, slot1, hidden) }.distinct().joinToString(" or ") { id -> data.abilitiesById[id]?.name ?: id }
}

/** The matchup footnote on the Pokémon page and in Compare, so the two never disagree. */
const val ABILITY_RULE_NOTE = "Counts an ability only when every ability it can have does this, like Levitate on Rotom-Wash."

/** [aAbility] / [bAbility] name the ability counted in [a] / [b], if any. */
data class MatchupRow(val type: String, val a: Double, val b: Double, val aAbility: String? = null, val bAbility: String? = null)

/** [rows] leaves out types that hit both sides for normal damage; [neutral] counts them. */
data class MatchupTable(val rows: List<MatchupRow>, val neutral: Int)

/** Rows read worst first for the pair: the bigger multiplier, then the smaller one, then type order. */
fun matchupTable(data: GameData, a: Species, b: Species): MatchupTable {
    val chart = data.typeChart
    val all = ALL_TYPES.map {
        MatchupRow(it, damageTaken(chart, a, it), damageTaken(chart, b, it), sureAbilityName(data, a, it), sureAbilityName(data, b, it))
    }
    val rows = all.filter { it.a != 1.0 || it.b != 1.0 }
        .sortedWith(compareByDescending<MatchupRow> { maxOf(it.a, it.b) }.thenByDescending { minOf(it.a, it.b) })
    return MatchupTable(rows, all.size - rows.size)
}

/** [shared]: types both are weak to, in row order; [aWeak] / [bWeak]: how many types each is weak to. */
data class MatchupSummary(val shared: List<String>, val aWeak: Int, val bWeak: Int)

fun matchupSummary(t: MatchupTable): MatchupSummary =
    MatchupSummary(t.rows.filter { it.a > 1.0 && it.b > 1.0 }.map { it.type }, t.rows.count { it.a > 1.0 }, t.rows.count { it.b > 1.0 })

/** The types to list: the ones that hit the two differently. The rest are told in words ([sameDamageText]). */
fun differingRows(t: MatchupTable): List<MatchupRow> = t.rows.filter { it.a != it.b }

/** "Both weak to Ice and Fairy", or "No shared weakness". */
fun sharedWeaknessText(s: MatchupSummary): String = if (s.shared.isEmpty()) "No shared weakness" else "Both weak to ${wordList(s.shared)}"

/** What hits both sides alike: "Both take ×½ damage from Fire. Both take normal damage from the other 5 types." */
fun sameDamageText(t: MatchupTable): String {
    val same = t.rows.filter { it.a == it.b }.groupBy { it.a }.entries.sortedByDescending { it.key }
        .map { (m, rows) -> "Both take ${if (m == 0.0) "no" else matchupWord(m).first} damage from ${wordList(rows.map { it.type })}." }
    val rest = when (t.neutral) { 0 -> null; 1 -> "Both take normal damage from the other type."; else -> "Both take normal damage from the other ${t.neutral} types." }
    return (same + listOfNotNull(rest)).joinToString(" ")
}

/** "Ice", "Ice and Fairy", "Ice, Rock and Fairy". */
internal fun wordList(words: List<String>): String = if (words.size < 2) words.joinToString("") else words.dropLast(1).joinToString(", ") + " and " + words.last()

/** TalkBack for one cell: "Rotom-Wash: immune to Ground (Levitate)", "Garchomp: weak to Ice, 4 times damage". */
fun matchupSpoken(name: String, type: String, m: Double, ability: String?): String {
    val what = when {
        m > 1.0 -> "weak to $type, ${m.toBigDecimal().stripTrailingZeros().toPlainString()} times damage"
        m == 1.0 -> "normal damage from $type"
        m == 0.0 -> "immune to $type"
        else -> "resists $type, " + when (m) { 0.5 -> "half damage"; 0.25 -> "quarter damage"; else -> "${matchupWord(m).first.drop(1)} damage" }
    }
    return "$name: $what" + (ability?.let { " ($it)" } ?: "")
}

/**
 * One line for the cells marked with * and the ability rule: "* Counted because every ability it can have does it:
 * Rotom-Wash (Levitate)." Null when no ability is counted.
 */
fun abilityFootnote(t: MatchupTable, aName: String, bName: String): String? {
    val parts = listOf(aName to t.rows.mapNotNull { it.aAbility }, bName to t.rows.mapNotNull { it.bAbility })
        .filter { it.second.isNotEmpty() }.map { (name, abilities) -> "$name (${abilities.distinct().joinToString(", ")})" }
    return if (parts.isEmpty()) null else "* Counted because every ability it can have does it: " + parts.joinToString(", ") + "."
}

/** ×2 -> ("×2", "Weak"); also ×1 "Neutral". Any other factor reads as "×N" with the word for its side of 1. */
fun matchupWord(m: Double): Pair<String, String> = when (m) {
    4.0 -> "×4" to "Weak"
    2.0 -> "×2" to "Weak"
    1.0 -> "×1" to "Neutral"
    0.5 -> "×½" to "Resists"
    0.25 -> "×¼" to "Resists"
    0.0 -> "×0" to "Immune"
    else -> "×${m.toBigDecimal().stripTrailingZeros().toPlainString()}" to when { m > 1.0 -> "Weak"; m > 0.0 -> "Resists"; else -> "Immune" }
}

/** The picker's list: the Dex's own Pokémon ([inDex]), every form on its own, without [exclude]. */
fun compareRoster(data: GameData, exclude: String? = null): List<Species> =
    data.species.filter { it.inDex && it.id != exclude }.sortedWith(compareBy({ it.num }, { it.name }))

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
