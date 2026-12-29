package app.pokihelp.feature.prep

import app.pokihelp.core.domain.Stat

/** Why "Find spread" is off; only a missing goal gets a reason (a running search shows its own dots). */
internal fun findSpreadReason(goalCount: Int, running: Boolean): String? = if (goalCount == 0 && !running) "Add a goal first" else null

/** The chip's order number (1-based), or null when the stat is not chosen. */
internal fun leftoverNumber(order: List<Stat>, stat: Stat): Int? = order.indexOf(stat).let { if (it < 0) null else it + 1 }
