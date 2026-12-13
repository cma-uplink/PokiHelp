package app.pokihelp.core.designsystem.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/** Square-ended bar: 2dp border, track, fill in 6dp blocks with 2dp gaps; blocks past [fill] up to [gainEnd] use [gainColor]. */
fun DrawScope.drawBlockBar(fill: Float, gainEnd: Float, fillColor: Color, gainColor: Color, track: Color, border: Color) {
    val b = 2.dp.toPx().let { kotlin.math.round(it).coerceAtLeast(1f) }
    val block = kotlin.math.round(6.dp.toPx())
    val gap = kotlin.math.round(2.dp.toPx())
    drawRect(border)
    val left = b; val top = b; val w = size.width - 2 * b; val h = size.height - 2 * b
    drawRect(track, Offset(left, top), Size(w, h))
    val fillX = w * fill.coerceIn(0f, 1f)
    val gainX = w * maxOf(fill, gainEnd).coerceIn(0f, 1f)
    var x = 0f
    while (x < gainX) {
        val end = minOf(x + block, gainX)
        val color = if (x < fillX) fillColor else gainColor
        drawRect(color, Offset(left + x, top), Size(end - x, h))
        x += block + gap
    }
}
