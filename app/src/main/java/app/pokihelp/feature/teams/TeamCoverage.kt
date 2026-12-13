package app.pokihelp.feature.teams

import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier

/** How many team members each attacking type hits for more than, less than, or zero damage. */
data class TypeCoverage(val type: String, val weak: Int, val resist: Int, val immune: Int) {
    /** Two or more members weak and fewer answers than that: the team's shared weak spot. */
    val weakSpot: Boolean get() = weak >= 2 && weak > resist + immune
}

/** Team defense by attacking type, most dangerous first. Types only: abilities (Levitate) and items (Air Balloon) are not counted. */
fun teamDefense(chart: TypeChart, memberTypes: List<List<String>>): List<TypeCoverage> =
    ALL_TYPES.map { attacking ->
        val m = memberTypes.map { multiplier(chart, attacking, it) }
        TypeCoverage(attacking, m.count { it > 1.0 }, m.count { it > 0.0 && it < 1.0 }, m.count { it == 0.0 })
    }.sortedByDescending { it.weak - it.resist - it.immune }
