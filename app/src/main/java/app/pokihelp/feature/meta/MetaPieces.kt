package app.pokihelp.feature.meta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.abs
import kotlin.math.round

/** The design's flat `.box` card: card fill, a 1dp quiet edge, no slab. Content sits [Dense.cardPad] in at the sides and [vertical] in at top and bottom. */
@Composable
internal fun MetaBox(modifier: Modifier = Modifier, vertical: Dp = 4.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.fillMaxWidth(), shape = PixelShapes.c8, color = MaterialTheme.pokiColors.cardFill, contentColor = c.onSurface,
        border = c.outlineVariant, depth = SlabDepth.None, role = null, feedback = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Dense.cardPad, vertical = vertical), content = content)
    }
}

/** The design's sparkline: a stepped teal line, 2dp, no baseline. Decorative: rows speak their trend. Draws nothing under two months. */
@Composable
internal fun TrendLine(trend: List<Double?>, modifier: Modifier = Modifier, width: Dp = 56.dp, height: Dp = 22.dp) {
    val color = MaterialTheme.pokiColors.value
    val points = trendPoints(trend) ?: return
    val max = points.max()
    val min = points.min()
    Canvas(modifier.size(width, height).clipToBounds()) { // the last step's 2dp stroke would overshoot the edge
        val line = round(2.dp.toPx())
        val step = size.width / points.size
        // Scaled between the lowest and highest month so small moves still show; a flat line sits in the middle.
        fun y(p: Double) = round(if (max == min) (size.height - line) / 2 else ((size.height - line) * (1 - (p - min) / (max - min))).toFloat())
        points.forEachIndexed { i, p ->
            val x = round(i * step)
            val yy = y(p)
            drawRect(color, Offset(x, yy), Size(round(step) + line, line))
            if (i > 0) { val py = y(points[i - 1]); drawRect(color, Offset(x, minOf(py, yy)), Size(line, abs(py - yy) + line)) }
        }
    }
}

/** The room a row keeps for its name, in sp: the widest one-word name. */
internal const val NAME_MIN_SP = 102f
