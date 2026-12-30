package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.domain.damage.SURE_KO
import java.util.Locale

/** "0%", "100%", else one decimal clamped so a near-certain chance never reads 100.0%. */
internal fun chanceText(p: Double): String = when {
    p <= 0.0 -> "0%"
    p >= SURE_KO -> "100%"
    else -> String.format(Locale.ROOT, "%.1f%%", (p * 100).coerceIn(0.1, 99.9))
}
