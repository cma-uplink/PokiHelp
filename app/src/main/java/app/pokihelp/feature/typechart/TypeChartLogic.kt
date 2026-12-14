package app.pokihelp.feature.typechart

import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.dualTypeDefense
import app.pokihelp.core.domain.multiplier

/** Defending pick: a tap toggles; with two picked, a third replaces the oldest. */
fun toggleDefending(selected: List<String>, type: String): List<String> = when {
    type in selected -> selected - type
    selected.size < 2 -> selected + type
    else -> listOf(selected[1], type)
}

/** Attacking pick: one type; tapping it again clears it. */
fun toggleAttacking(selected: String?, type: String): String? = if (selected == type) null else type

/** ×4, ×2, ×½, ×¼, ×0 for the picked types, empty groups dropped; nothing picked gives nothing. */
fun defendingGroups(chart: TypeChart, types: List<String>): List<Pair<Double, List<String>>> =
    if (types.isEmpty()) emptyList() else dualTypeDefense(chart, types[0], types.getOrNull(1))

private val ATTACK_GROUPS = listOf(2.0 to "Super effective", 0.5 to "Not very effective", 0.0 to "No effect")

/** Defending types hit ×2, ×½ and ×0 by [type], empty groups dropped. */
fun attackingGroups(chart: TypeChart, type: String): List<Pair<Double, List<String>>> =
    ATTACK_GROUPS.mapNotNull { (m, _) ->
        ALL_TYPES.filter { multiplier(chart, type, listOf(it)) == m }.takeIf { it.isNotEmpty() }?.let { m to it }
    }

fun attackWord(multiplier: Double): String = ATTACK_GROUPS.first { it.first == multiplier }.second
