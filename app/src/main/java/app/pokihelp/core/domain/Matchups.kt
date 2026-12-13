package app.pokihelp.core.domain

typealias TypeChart = Map<String, Map<String, Double>>

/** Weakness groups in display order: ×4, ×2, ×½, ×¼, ×0. */
val GROUP_ORDER = listOf(4.0, 2.0, 0.5, 0.25, 0.0)

fun multiplier(chart: TypeChart, attacking: String, defending: List<String>): Double =
    defending.fold(1.0) { acc, def -> acc * (chart[attacking]?.get(def) ?: 1.0) }

fun defensiveMatchups(chart: TypeChart, types: List<String>): Map<String, Double> =
    ALL_TYPES.associateWith { multiplier(chart, it, types) }

fun weaknessGroups(matchups: Map<String, Double>): List<Pair<Double, List<String>>> =
    GROUP_ORDER.mapNotNull { mult ->
        val types = ALL_TYPES.filter { matchups[it] == mult }
        if (types.isEmpty()) null else mult to types
    }

fun dualTypeDefense(chart: TypeChart, type1: String, type2: String?): List<Pair<Double, List<String>>> =
    weaknessGroups(defensiveMatchups(chart, listOfNotNull(type1, type2).distinct()))

data class CoverageResult(val best: Map<String, Double>, val notVeryEffective: List<String>)

fun coverage(chart: TypeChart, moveTypes: List<String>): CoverageResult {
    val best = ALL_TYPES.associateWith { def ->
        moveTypes.maxOfOrNull { multiplier(chart, it, listOf(def)) } ?: 1.0
    }
    return CoverageResult(best, ALL_TYPES.filter { best.getValue(it) <= 1.0 })
}
