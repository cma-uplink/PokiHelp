package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/** Whole pixels of the [trackPx] track covered by [fraction]: any fill above zero shows at least 1 px, never past the track. */
internal fun valueBarFill(fraction: Float, trackPx: Float): Float {
    if (fraction <= 0f || trackPx <= 0f) return 0f
    return kotlin.math.round(trackPx * fraction.coerceAtMost(1f)).coerceIn(1f, trackPx)
}

/**
 * The one value bar: 1dp border, [track], one continuous [value] fill up to [fill], and from there to [gainEnd] in [gain].
 * No stripes: length carries the value, the number sits beside it.
 */
fun DrawScope.drawValueBar(fill: Float, gainEnd: Float, value: Color, gain: Color, track: Color, border: Color) {
    val b = PixelLines.outline.toPx().let { kotlin.math.round(it).coerceAtLeast(1f) }
    drawRect(border)
    val w = size.width - 2 * b; val h = size.height - 2 * b
    drawRect(track, Offset(b, b), Size(w, h))
    val gainPx = valueBarFill(maxOf(fill, gainEnd), w)
    if (gainPx > 0f) drawRect(gain, Offset(b, b), Size(gainPx, h))
    val fillPx = valueBarFill(fill, w)
    if (fillPx > 0f) drawRect(value, Offset(b, b), Size(fillPx, h))
}
