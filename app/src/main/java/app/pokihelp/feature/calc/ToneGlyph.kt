package app.pokihelp.feature.calc

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusIcon
import app.pokihelp.core.designsystem.pokiColors

/**
 * The status system's glyph on its own, beside a line of words (wave 3, item 7): ✓ in green, ! in amber, ▲ in red, flat-tinted
 * like the [app.pokihelp.core.designsystem.components.StatusBadge] glyphs, so a note never shows the old yellow ⚠ or the blue ⓘ.
 * A neutral note has no glyph at all: its words carry it.
 */
@Composable
internal fun ToneGlyph(tone: StatusTone, modifier: Modifier = Modifier, size: Dp = Dense.glyph, contentDescription: String? = null) {
    if (tone == StatusTone.NEUTRAL) return
    PixelImage(statusIcon(tone), size, contentDescription, modifier, tint = toneInk(tone))
}

/** The ink of a bare [ToneGlyph] on the page. */
@Composable
internal fun toneInk(tone: StatusTone): Color = when (tone) {
    StatusTone.GOOD -> MaterialTheme.pokiColors.success
    StatusTone.WARN -> MaterialTheme.pokiColors.warning
    StatusTone.BAD -> MaterialTheme.colorScheme.error
    StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}
