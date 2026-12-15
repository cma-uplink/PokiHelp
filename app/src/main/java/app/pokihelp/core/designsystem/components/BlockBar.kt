package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/**
 * Whole blocks lit for [fillPx] of a [trackPx] track: a block shows when at least half of it is covered, at least one
 * for any fill above zero, never more than fit.
 */
internal fun wholeBlocks(fillPx: Float, trackPx: Float, blockPx: Float, gapPx: Float): Int {
    if (fillPx <= 0f || blockPx <= 0f) return 0
    val fit = ((trackPx + gapPx) / (blockPx + gapPx)).toInt()
    return ((fillPx + gapPx + blockPx / 2f) / (blockPx + gapPx)).toInt().coerceIn(1, fit.coerceAtLeast(1))
}

/**
 * Square-ended bar: 1dp border, track, fill in whole 6dp blocks with 2dp gaps; blocks past [fill] up to [gainEnd] use [gainColor].
 * [gapColor], when set, shows in the gaps between lit blocks (dark dividers that read as one per point); the unlit track is unchanged.
 */
fun DrawScope.drawBlockBar(fill: Float, gainEnd: Float, fillColor: Color, gainColor: Color, track: Color, border: Color, gapColor: Color? = null) {
    val b = PixelLines.outline.toPx().let { kotlin.math.round(it).coerceAtLeast(1f) }
    val block = kotlin.math.round(6.dp.toPx())
    val gap = kotlin.math.round(2.dp.toPx())
    drawRect(border)
    val left = b; val top = b; val w = size.width - 2 * b; val h = size.height - 2 * b
    drawRect(track, Offset(left, top), Size(w, h))
    val fillBlocks = wholeBlocks(w * fill.coerceIn(0f, 1f), w, block, gap)
    val gainBlocks = wholeBlocks(w * maxOf(fill, gainEnd).coerceIn(0f, 1f), w, block, gap)
    if (gapColor != null && gainBlocks > 0) {
        val litEnd = minOf((gainBlocks - 1) * (block + gap) + block, w) // the last lit block's end
        drawRect(gapColor, Offset(left, top), Size(litEnd, h))
    }
    for (i in 0 until gainBlocks) {
        val x = i * (block + gap)
        drawRect(if (i < fillBlocks) fillColor else gainColor, Offset(left + x, top), Size(minOf(block, w - x), h))
    }
}
