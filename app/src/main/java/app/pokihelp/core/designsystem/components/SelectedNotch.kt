package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.selection
import kotlin.math.round

/** Rows of the notch, top first, in pixel steps from the corner: 3, then 2, then 1 (a stepped triangle). */
internal val NOTCH_ROWS = listOf(3, 2, 1)

/**
 * The cells of the corner notch as (column from the end edge, row from the top), one per pixel step: a stepped triangle
 * pointing into the corner. Pure, so the shape is testable.
 */
internal fun notchCells(): List<Pair<Int, Int>> = NOTCH_ROWS.flatMapIndexed { row, n -> (0 until n).map { col -> col to row } }

/**
 * UI audit A1: the small stepped notch in the top end corner of a selected control, in the selection's own ink, so selected
 * is never colour alone. [inset] keeps it clear of the 1dp border and the pixel corner.
 */
@Composable
fun BoxScope.SelectedNotch(color: Color = MaterialTheme.selection.notch, inset: androidx.compose.ui.unit.Dp = 3.dp) {
    Box(
        Modifier.matchParentSize().drawBehind {
            val step = round(2.dp.toPx()).coerceAtLeast(1f)
            val pad = round(inset.toPx())
            val rtl = layoutDirection == LayoutDirection.Rtl
            for ((col, row) in notchCells()) {
                val x = if (rtl) pad + col * step else size.width - pad - (col + 1) * step
                drawRect(color, Offset(x, pad + row * step), Size(step, step))
            }
        },
    )
}
