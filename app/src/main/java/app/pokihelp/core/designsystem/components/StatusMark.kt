package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.pokiColors

/** How much of a mark's box its glyph fills from top to bottom: 10dp in the 16dp box of a text line. */
private const val MARK_PART = 0.625f

/**
 * A status glyph on its own, in the one vocabulary of [StatusBadge]: ✓ green, ! amber, ▲ red, in the tone's readable ink. Neutral has
 * no glyph (its line carries a word), so it draws nothing, or only its space when [keepSpace].
 * [tight]: only as wide as its glyph, for a line that starts with the mark at the page's edge.
 * Decorative unless [spoken] is given: the line beside it says the state in words.
 */
@Composable
fun StatusMark(tone: StatusTone, modifier: Modifier = Modifier, size: Dp = Dense.glyph, keepSpace: Boolean = false, spoken: String? = null, tint: Color = statusInk(tone), tight: Boolean = false) {
    val glyph = statusGlyph(tone)
    if (glyph == null) {
        if (keepSpace) Spacer(modifier.size(size))
        return
    }
    Box(if (tight) modifier.height(size) else modifier.size(size), contentAlignment = Alignment.Center) { PixelGlyph(glyph, height = size * MARK_PART, tint = tint, contentDescription = spoken) }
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
