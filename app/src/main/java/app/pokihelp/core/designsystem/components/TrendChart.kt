package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.round

/** A trend line (A9-13): 64 dp high, a straight 2 dp line in value with a 6 dp square on the last point and one soft line under it, no grid. [points] are 0..1, oldest first. */
@Composable
fun TrendChart(points: List<Float>, contentDescription: String, modifier: Modifier = Modifier) {
    require(points.size >= 2)
    val value = MaterialTheme.pokiColors.value
    val ground = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(64.dp).semantics { this.contentDescription = contentDescription }) {
        val mark = round(6.dp.toPx())
        val hair = round(1.dp.toPx()).coerceAtLeast(1f)
        val groundY = round(58.dp.toPx())
        drawRect(ground, Offset(0f, groundY), Size(size.width, hair))
        val start = 2.dp.toPx()
        val step = (size.width - 4.dp.toPx() - start) / (points.size - 1)
        // The mark stays whole: the highest point is half a mark under the top, the lowest one half a mark over the ground line.
        val top = mark / 2; val bottom = groundY - mark / 2
        fun at(i: Int) = Offset(start + i * step, bottom - (bottom - top) * points[i].coerceIn(0f, 1f))
        for (i in 1 until points.size) drawLine(value, at(i - 1), at(i), strokeWidth = 2.dp.toPx())
        val end = at(points.lastIndex)
        drawRect(value, Offset(round(end.x - mark / 2), round(end.y - mark / 2)), Size(mark, mark))
    }
}
