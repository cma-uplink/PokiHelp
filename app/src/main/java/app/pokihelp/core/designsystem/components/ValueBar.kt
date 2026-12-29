package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.HpBarColors
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.round

/** Every bar is square and 8 dp high (A9-13); the HP bar alone is 16. */
internal val BarHeight = 8.dp
internal val HpBarHeight = 16.dp

/** Whole pixels of the [trackPx] track covered by [fraction]: any fill above zero shows at least 1 px, never past the track. */
internal fun valueBarFill(fraction: Float, trackPx: Float): Float {
    if (fraction <= 0f || trackPx <= 0f) return 0f
    return round(trackPx * fraction.coerceAtMost(1f)).coerceIn(1f, trackPx)
}

/** The one value bar: a flat [track] and one [value] fill, no border and no stripes. Length carries the value, the number sits beside it. */
internal fun DrawScope.drawValueBar(fill: Float, value: Color, track: Color) {
    drawRect(track)
    val px = valueBarFill(fill, size.width)
    if (px > 0f) drawRect(value, size = Size(px, size.height))
}

/** Stripes of 2 dp in [a] and [b], from [from] to [to] px: the part a roll may or may not reach. */
private fun DrawScope.drawRollStripes(a: Color, b: Color, from: Float, to: Float) {
    if (to <= from) return
    val stripe = round(2.dp.toPx()).coerceAtLeast(1f)
    clipRect(left = from, right = to) {
        var x = from; var i = 0
        while (x < to) { drawRect(if (i % 2 == 0) a else b, Offset(x, 0f), Size(stripe, size.height)); x += stripe; i++ }
    }
}

/** The 1 dp edge of a bar and its track; the fill is drawn over both, so the edge shows only round the empty part. */
private fun DrawScope.drawEdgedTrack(edge: Color, track: Color) {
    val b = round(PixelLines.outline.toPx()).coerceAtLeast(1f)
    drawRect(edge)
    drawRect(track, Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b))
}

/**
 * Damage with its roll range (A9-13): solid [color] up to the [low] roll, stripes from there to the [high] one, as fractions of
 * max HP; past 100 % the bar is full. 8 dp, or 6 in a result row. The words beside it say the numbers, so TalkBack skips the bar.
 */
@Composable
fun RollBar(low: Float, high: Float, color: Color, modifier: Modifier = Modifier, height: Dp = BarHeight) {
    val track = MaterialTheme.pokiColors.track
    val edge = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawEdgedTrack(edge, track)
        val lowPx = valueBarFill(low, size.width)
        if (lowPx > 0f) drawRect(color, size = Size(lowPx, size.height))
        drawRollStripes(color, track, lowPx, valueBarFill(high, size.width))
    }
}

/**
 * The app's one HP bar (fixed colours in light and dark): HP left up to [hpLeft], stripes up to [rollEnd] (the roll range), and
 * with [sitrusTick] a 1 dp line at 50 %. Fractions of max HP, 0..1. HP left above zero keeps at least a 2 dp sliver, so 1 HP of a
 * big pool (Sturdy, a Sash) still shows.
 */
@Composable
fun HpBar(
    hpLeft: Float, rollEnd: Float, sitrusTick: Boolean, contentDescription: String, modifier: Modifier = Modifier, height: Dp = HpBarHeight,
) {
    val edge = MaterialTheme.colorScheme.outline
    Canvas(modifier.fillMaxWidth().height(height).semantics { this.contentDescription = contentDescription }) {
        drawEdgedTrack(edge, HpBarColors.Track)
        val left = if (hpLeft > 0f) maxOf(valueBarFill(hpLeft, size.width), round(2.dp.toPx())) else 0f
        if (left > 0f) drawRect(HpBarColors.HpLeft, size = Size(left, size.height))
        drawRollStripes(HpBarColors.RollA, HpBarColors.RollB, left, valueBarFill(rollEnd, size.width))
        if (sitrusTick) {
            val line = round(1.dp.toPx()).coerceAtLeast(1f)
            drawRect(HpBarColors.Ink, Offset(round(size.width / 2), 0f), Size(line, size.height))
        }
    }
}
