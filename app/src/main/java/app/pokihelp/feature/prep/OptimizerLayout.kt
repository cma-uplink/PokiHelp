package app.pokihelp.feature.prep

import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.pro.prep.MAX_GOALS

/** The Pokémon header's second line: build and where it came from, kept on one wrapping line. */
internal fun setHeaderLine(nature: String, item: String, source: String): String = "$nature · $item · $source"

/** Which action wears the gold fill: one per screen state. */
internal enum class OptimizerGold { ADD_GOAL, FIND_SPREAD }

internal fun optimizerGold(goalCount: Int): OptimizerGold = if (goalCount == 0) OptimizerGold.ADD_GOAL else OptimizerGold.FIND_SPREAD

/** Why "Find spread" is off; only a missing goal gets a reason (a running search is its own progress). */
internal fun findSpreadReason(goalCount: Int, running: Boolean): String? = if (goalCount == 0 && !running) "Add a goal first" else null

internal fun goalCountText(count: Int): String = "$count of $MAX_GOALS"

/** Six chips on one row when they fit, else two rows of three. */
internal fun leftoverColumns(availableDp: Float, chipNeedDp: Float, gapDp: Float = 6f): Int =
    if (6 * chipNeedDp + 5 * gapDp <= availableDp) 6 else 3

/** The chip's order number (1-based), or null when the stat is not chosen. */
internal fun leftoverNumber(order: List<Stat>, stat: Stat): Int? = order.indexOf(stat).let { if (it < 0) null else it + 1 }
