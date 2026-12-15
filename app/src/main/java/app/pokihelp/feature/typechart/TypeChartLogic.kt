package app.pokihelp.feature.typechart

import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.dualTypeDefense
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.weakness.timesText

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

fun attackWord(multiplier: Double): String = ATTACK_GROUPS.firstOrNull { it.first == multiplier }?.second ?: "Neutral"

/** The word on a defending result row. */
fun defendWord(multiplier: Double): String = when (multiplier) {
    4.0 -> "Very weak"
    2.0 -> "Weak"
    0.5 -> "Resists"
    0.25 -> "Strongly resists"
    0.0 -> "Immune"
    else -> "Neutral"
}

/** Matrix axis label: "FIR", "WAT"... (unique for the 18 types). */
fun typeAbbr(type: String): String = type.take(3).uppercase()

/** "Fire attacking: ×2 on 4 · ×½ on 4" (the traced row). */
fun rowSummary(chart: TypeChart, type: String): String =
    "$type attacking: " + attackingGroups(chart, type).joinToString(" · ") { (m, ts) -> "${timesText(m)} on ${ts.size}" }

/** "Grass defending: ×2 from 5 · ×½ from 4" (the traced column). */
fun columnSummary(chart: TypeChart, type: String): String =
    "$type defending: " + defendingGroups(chart, listOf(type)).joinToString(" · ") { (m, ts) -> "${timesText(m)} from ${ts.size}" }

/** Most picker columns (9, 6, 5, 4, 3, else 2) whose [tile]-wide tiles and [gap]s fit in [width]: a type name is never cut. */
fun gridColumns(width: Float, tile: Float, gap: Float): Int =
    listOf(9, 6, 5, 4, 3).firstOrNull { it * tile + (it - 1) * gap <= width } ?: 2
