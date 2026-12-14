package app.pokihelp.feature.teams

import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier

/** How many team members each attacking type hits for more than, less than, or zero damage. */
data class TypeCoverage(val type: String, val weak: Int, val resist: Int, val immune: Int) {
    /** Two or more members weak and fewer answers than that: the team's shared weak spot. */
    val weakSpot: Boolean get() = weak >= 2 && weak > resist + immune
    /** Nobody is weak to, resists or is immune to this type: shown only as a chip in the Neutral row. */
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

/** One line at the top of the weaknesses card: the biggest risk, "No weak spots.", or a prompt when the team is empty. */
fun defenseSummary(list: List<TypeCoverage>): String {
    if (list.all { it.neutral }) return "Add Pokémon to see the summary."
    val top = sortedForGrid(list).first()
    if (top.net <= 0) return "No weak spots."
    val w = countWords(top)
    return "Biggest risk: ${top.type}, " + (if (w.size == 1) w[0] else w.dropLast(1).joinToString(", ") + " and " + w.last()) + "."
}

/** The weaknesses card's sections, each in the order of the list they came from. */
data class DefenseGroups(val weakTo: List<TypeCoverage>, val even: List<TypeCoverage>, val resisted: List<TypeCoverage>, val neutral: List<TypeCoverage>)

/** Weak to: weak > answers. Even: weak == answers > 0. Resisted: answers > weak. Neutral: no counts at all. */
fun defenseGroups(list: List<TypeCoverage>) = DefenseGroups(
    weakTo = list.filter { it.net > 0 },
    even = list.filter { it.net == 0 && !it.neutral },
    resisted = list.filter { it.net < 0 },
    neutral = list.filter { it.neutral },
)
