package app.pokihelp.feature.teams

import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier

/** How many team members each attacking type hits for more than, less than, or zero damage. */
data class TypeCoverage(val type: String, val weak: Int, val resist: Int, val immune: Int) {
    /** Two or more members weak and fewer answers than that: the team's shared weak spot. */
    val weakSpot: Boolean get() = weak >= 2 && weak > resist + immune
    /** Nobody is weak to, resists or is immune to this type: it gets no tile, only a chip in the Neutral row. */
    val neutral: Boolean get() = weak + resist + immune == 0
}

/** Team defense by attacking type in [sortedForGrid] order. Types only: abilities (Levitate) and items (Air Balloon) are not counted. */
fun teamDefense(chart: TypeChart, memberTypes: List<List<String>>): List<TypeCoverage> =
    sortedForGrid(ALL_TYPES.map { attacking ->
        val m = memberTypes.map { multiplier(chart, attacking, it) }
        TypeCoverage(attacking, m.count { it > 1.0 }, m.count { it > 0.0 && it < 1.0 }, m.count { it == 0.0 })
    })

private val TypeCoverage.net get() = weak - resist - immune

/** Weak spots first, then most dangerous (weak minus answers), then type order. */
fun sortedForGrid(list: List<TypeCoverage>): List<TypeCoverage> =
    list.sortedWith(compareByDescending<TypeCoverage> { it.weakSpot }.thenByDescending { it.net }.thenBy { ALL_TYPES.indexOf(it.type) })

/** "2 weak", "1 resist", "1 immune" (zeroes left out), or "Neutral". */
fun countWords(cov: TypeCoverage): List<String> = listOfNotNull(
    cov.weak.takeIf { it > 0 }?.let { "$it weak" },
    cov.resist.takeIf { it > 0 }?.let { "$it resist" },
    cov.immune.takeIf { it > 0 }?.let { "$it immune" },
).ifEmpty { listOf("Neutral") }

/** One line above the grid: the biggest risk, "No weak spots.", or a prompt when the team is empty. */
fun defenseSummary(list: List<TypeCoverage>): String {
    if (list.all { it.neutral }) return "Add Pokémon to see the summary."
    val top = sortedForGrid(list).first()
    if (top.net <= 0) return "No weak spots."
    val w = countWords(top)
    return "Biggest risk: ${top.type}, " + (if (w.size == 1) w[0] else w.dropLast(1).joinToString(", ") + " and " + w.last()) + "."
}

/** The neutral types' names, in [list]'s order. */
fun neutralTypes(list: List<TypeCoverage>): List<String> = list.filter { it.neutral }.map { it.type }

/** Tiles per row: as many as fit at [minTilePx] wide with [gapPx] between them, at least one. */
fun typeGridColumns(availablePx: Int, minTilePx: Int, gapPx: Int): Int = ((availablePx + gapPx) / (minTilePx + gapPx)).coerceAtLeast(1)
