package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.round

/** Stepped 4dp primary line over 2 gridlines with a square end marker. [points] are 0..1, oldest first. */
@Composable
fun TrendChart(points: List<Float>, contentDescription: String, modifier: Modifier = Modifier) {
    require(points.size >= 2)
    val c = MaterialTheme.colorScheme
    Canvas(modifier.fillMaxWidth().height(96.dp).semantics { this.contentDescription = contentDescription }) {
        val line = round(4.dp.toPx())
        val grid = round(2.dp.toPx())
        val marker = round(12.dp.toPx())
        for (g in listOf(1f / 3, 2f / 3)) drawRect(c.outlineVariant, Offset(0f, round(size.height * g)), Size(size.width - marker, grid))
        val stepW = (size.width - marker) / points.size
        fun y(p: Float) = round((size.height - line - marker / 2) * (1f - p.coerceIn(0f, 1f)) + marker / 2)
        points.forEachIndexed { i, p ->
            val x = round(i * stepW)
            drawRect(c.primary, Offset(x, y(p)), Size(round(stepW) + line, line))
            if (i > 0) {
                val top = minOf(y(p), y(points[i - 1])); val bottom = maxOf(y(p), y(points[i - 1]))
                drawRect(c.primary, Offset(x, top), Size(line, bottom - top + line))
            }
        }
        val endX = round(points.size * stepW); val endY = y(points.last()) + line / 2 - marker / 2
        drawRect(c.outline, Offset(endX - marker / 2, endY), Size(marker, marker))
        drawRect(c.primaryContainer, Offset(endX - marker / 2 + grid, endY + grid), Size(marker - 2 * grid, marker - 2 * grid))
    }
}

@Composable
internal fun TrendChartSamples() = Column(Modifier.padding(16.dp)) {
    PixelCardFree {
        TrendChart(listOf(0.1f, 0.2f, 0.35f, 0.5f, 0.65f, 0.8f, 0.9f), "Style specimen, not data")
        Text("Style specimen: stepped 4dp line, 2 gridlines, square end marker. Not data.", style = MaterialTheme.pokiType.caption)
    }
}

/** Local frame so this file doesn't depend on Task 2's PixelCard (parallel tasks). */
@Composable
private fun PixelCardFree(content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(8.dp)) { content() }

@Preview(showBackground = true) @Composable private fun TrendLight() = PokiHelpTheme(darkTheme = false) { Surface { TrendChartSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TrendDark() = PokiHelpTheme(darkTheme = true) { Surface { TrendChartSamples() } }
