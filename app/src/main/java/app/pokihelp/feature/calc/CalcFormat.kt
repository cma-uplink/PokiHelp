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
