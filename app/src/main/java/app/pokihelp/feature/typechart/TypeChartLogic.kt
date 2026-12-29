package app.pokihelp.feature.typechart

import app.pokihelp.core.data.Move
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

/** The most attacking types at once: the moves of one Pokémon. */
const val MAX_ATTACKING = 4

/** Attacking pick: a tap toggles; with four picked, a fifth replaces the oldest. */
fun toggleAttacking(selected: List<String>, type: String): List<String> = when {
    type in selected -> selected - type
    selected.size < MAX_ATTACKING -> selected + type
    else -> selected.drop(1) + type
}

/** ×4, ×2, ×½, ×¼, ×0 for the picked types, empty groups dropped; nothing picked gives nothing. */
fun defendingGroups(chart: TypeChart, types: List<String>): List<Pair<Double, List<String>>> =
    if (types.isEmpty()) emptyList() else dualTypeDefense(chart, types[0], types.getOrNull(1))

private val ATTACK_GROUPS = listOf(2.0 to "Super effective", 0.5 to "Not very effective", 0.0 to "No effect")

/** Single defending types hit ×2, ×½ and ×0 by the best of [types], empty groups dropped; nothing picked gives nothing. */
fun attackingGroups(chart: TypeChart, types: List<String>): List<Pair<Double, List<String>>> =
    if (types.isEmpty()) emptyList() else ATTACK_GROUPS.mapNotNull { (m, _) ->
        ALL_TYPES.filter { d -> types.maxOf { multiplier(chart, it, listOf(d)) } == m }.takeIf { it.isNotEmpty() }?.let { m to it }
    }

fun attackingGroups(chart: TypeChart, type: String): List<Pair<Double, List<String>>> = attackingGroups(chart, listOf(type))

fun attackWord(multiplier: Double): String = ATTACK_GROUPS.firstOrNull { it.first == multiplier }?.second ?: "Neutral"

/** The word in a defending result's badge, after its multiplier. */
fun defendWord(multiplier: Double): String = when (multiplier) {
    4.0, 2.0 -> "Weak"
    0.5, 0.25 -> "Resists"
    0.0 -> "Immune"
    else -> "Neutral"
}

/** The word in an attacking result's badge. */
fun strikeWord(multiplier: Double): String = when (multiplier) { 2.0 -> "Strong"; 0.5 -> "Resisted"; 0.0 -> "No effect"; else -> "Neutral" }

/** "Fire attacking: ×2 on 4 · ×½ on 4" (the traced row). */
fun rowSummary(chart: TypeChart, type: String): String =
    "$type attacking: " + attackingGroups(chart, type).joinToString(" · ") { (m, ts) -> "${timesText(m)} on ${ts.size}" }

/** "Grass defending: ×2 from 5 · ×½ from 4" (the traced column). */
fun columnSummary(chart: TypeChart, type: String): String =
    "$type defending: " + defendingGroups(chart, listOf(type)).joinToString(" · ") { (m, ts) -> "${timesText(m)} from ${ts.size}" }

/** Matrix cell side: the axis column and 18 types share the width (19 cells), capped at 40 dp on wide windows. */
fun matrixCellDp(availableDp: Float): Float = minOf(availableDp / 19f, 40f)

/** The cell of the 19 x 19 chart under a finger at [x], [y] (all in the same unit); -1 is an axis. Null outside the chart. */
fun matrixCellAt(x: Float, y: Float, cell: Float): Pair<Int, Int>? {
    if (cell <= 0f || x < 0f || y < 0f || x >= cell * 19 || y >= cell * 19) return null
    return ((y / cell).toInt() - 1) to ((x / cell).toInt() - 1)
}

/** The trace readout in full (the strip shows one line of it; TalkBack reads all): a cell, a row or column summary, or the hint. */
fun traceText(chart: TypeChart, row: Int, col: Int): String = when {
    row >= 0 && col >= 0 -> multiplier(chart, ALL_TYPES[row], listOf(ALL_TYPES[col])).let { m ->
        "${ALL_TYPES[row]} hits ${ALL_TYPES[col]} ${timesText(m)}: ${attackWord(m).lowercase()}"
    }
    row >= 0 -> rowSummary(chart, ALL_TYPES[row])
    col >= 0 -> columnSummary(chart, ALL_TYPES[col])
    else -> "Tap a cell to trace it"
}

/** What TalkBack reads for a whole matrix row, in place of its 18 cells. */
fun rowSpoken(chart: TypeChart, type: String): String =
    "$type attacking. " + attackingGroups(chart, type).joinToString(" ") { (m, ts) -> "${attackWord(m)} on ${ts.joinToString(", ")}." } + " Others neutral."

/** The moves of [type], the strongest first, then by name. */
fun typeMoves(moves: List<Move>, type: String): List<Move> = moves.filter { it.type == type }.sortedWith(compareByDescending<Move> { it.power }.thenBy { it.name })
