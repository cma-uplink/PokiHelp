package app.pokihelp.feature.calc

import java.util.Locale

/** "46.5–55.4%": one decimal each, en dash. */
fun formatRange(minPercent: Double, maxPercent: Double): String =
    String.format(Locale.ROOT, "%.1f–%.1f%%", minPercent, maxPercent)

/** "GARCHOMP EARTHQUAKE → INCINEROAR". */
fun headline(attacker: String, move: String, defender: String): String =
    "$attacker $move → $defender".uppercase(Locale.ROOT)

/** HP bar as fractions of max HP from the left: [0, safe) is left even after the top roll; [safe, rollEnd) is the roll range. */
data class HpSegments(val safe: Double, val rollEnd: Double)

fun hpSegments(min: Int, max: Int, hp: Int): HpSegments =
    HpSegments((1.0 - max.toDouble() / hp).coerceIn(0.0, 1.0), (1.0 - min.toDouble() / hp).coerceIn(0.0, 1.0))

const val PERCENT_BIG = 44
const val PERCENT_SMALL = 22
/** Headline size on Compact phones: one step under [PERCENT_BIG]. */
const val PERCENT_COMPACT = 32
/** Headline size on narrow windows (under 360dp): one more step down. */
const val PERCENT_NARROW = 28

/** [big] (44sp, or 32sp on Compact) when the big text fits the available width (px), else 22sp. */
fun pickPercentSize(bigWidthPx: Int, availablePx: Int, big: Int = PERCENT_BIG): Int = if (bigWidthPx <= availablePx) big else PERCENT_SMALL
