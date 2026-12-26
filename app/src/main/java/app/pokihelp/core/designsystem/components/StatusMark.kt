package app.pokihelp.feature.datastatus

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusIcon
import app.pokihelp.core.designsystem.pokiColors

/**
 * Wave 3 item 7: a status glyph on its own, in the one vocabulary of [app.pokihelp.core.designsystem.components.StatusBadge]
 * (✓ green, ! amber, ▲ red). Neutral has no glyph: a neutral line carries its word only, so this draws nothing for it.
 * Decorative: the line beside it says the state in words.
 */
@Composable
fun StatusMark(tone: StatusTone, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    if (tone == StatusTone.NEUTRAL) return
    PixelImage(statusIcon(tone), size, null, modifier, tint = statusInk(tone))
}

/** The ink of a [StatusMark]: the readable foreground of each tone on the page (not on its container). */
@Composable
fun statusInk(tone: StatusTone): Color {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    return when (tone) {
        StatusTone.GOOD -> x.success
        StatusTone.WARN -> x.warning
        StatusTone.BAD -> c.error
        StatusTone.NEUTRAL -> c.onSurfaceVariant
    }
}
