package app.pokihelp.core.designsystem.components

import java.util.Locale

/** 63.8 -> "63.8%", 0.0 -> "0%", 50.0 -> "50%". */
fun formatPercent(value: Double): String {
    val s = String.format(Locale.ROOT, "%.1f", value)
    return (if (s.endsWith(".0")) s.dropLast(2) else s) + "%"
}
