package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.floor

/** How often the code moves on: slower under reduced motion, never still, so a long wait does not look frozen. */
internal fun progressFrameMs(reduced: Boolean): Long = (if (reduced) PokiMotion.reducedProgressFrameMs else PokiMotion.progressFrameMs).toLong()

/** A digit is 3 by 5 pixels with one pixel beside it. */
private const val CELL = 4
/** Two rows of digits with a pixel above, between and below them, the pipe's walls, and the collars that stand out by one. */
private const val PIPE = 17

/** Whether the digit in [cell] of [row] is a 1. [cell] counts along the stream, so a digit stays itself while it moves. */
internal fun isOne(row: Int, cell: Int): Boolean {
    val h = (cell * 374761393 + row * 668265263).let { (it xor (it ushr 13)) * 1274126177 }
    return (h xor (h ushr 16)) and 1 == 1
}

/** How many pixels [row] has moved at [frame]: the upper row runs twice as fast. */
internal fun codeShift(row: Int, frame: Int): Int = frame * (2 - row)

/**
 * The loading bar (owner 2027-01-01): green 1s and 0s run through a pipe, and the pipe fills up to [progress]. Null: no end known, so the
 * code runs through all of it. For work that is under way only; a share or a goal is a [PixelProgressBar].
 */
@Composable
fun CodeProgressBar(progress: Float?, modifier: Modifier = Modifier) {
    val wall = MaterialTheme.colorScheme.outline
    val frameMs = progressFrameMs(rememberReducedMotion())
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(frameMs) { while (true) { delay(frameMs); frame++ } }
    Canvas(
        modifier.fillMaxWidth().height(26.dp).semantics {
            progressBarRangeInfo = if (progress == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        },
    ) {
        val p = floor(size.height / PIPE).coerceAtLeast(1f)
        val top = floor((size.height - PIPE * p) / 2)
        // The pipe, then a collar at each end.
        box(wall, 0f, top + p, size.width, 15 * p)
        box(EMPTY, p, top + 2 * p, size.width - 2 * p, 13 * p)
        val inside = size.width - 6 * p
        val filled = if (progress == null) inside else floor(inside * progress.coerceIn(0f, 1f) / p) * p
        if (filled > 0f) {
            box(FILLED, 3 * p, top + 2 * p, filled, 13 * p)
            clipRect(3 * p, top + 2 * p, 3 * p + filled, top + 15 * p) { for (row in 0..1) codeRow(row, codeShift(row, frame), 3 * p, top + (3 + row * 6) * p, filled, p) }
            if (progress != null && progress < 1f) box(FRONT, 3 * p + filled - p, top + 2 * p, p, 13 * p)
        }
        for (x in floatArrayOf(0f, size.width - 3 * p)) box(wall, x, top, 3 * p, PIPE * p)
    }
}

private fun DrawScope.box(color: Color, x: Float, y: Float, w: Float, h: Float) = drawRect(color, Offset(x, y), Size(w, h))

/** The digits of [row], moved [shift] pixels of [p] to the right, from [left] over [width]. */
private fun DrawScope.codeRow(row: Int, shift: Int, left: Float, y: Float, width: Float, p: Float) {
    val whole = Math.floorDiv(shift, CELL)
    val rest = Math.floorMod(shift, CELL)
    for (i in -1..(width / (CELL * p)).toInt()) {
        val cell = i - whole
        val x = left + (i * CELL + rest) * p
        val color = if (isOne(row + 2, cell)) BRIGHT else SOFT
        if (isOne(row, cell)) {
            box(color, x + p, y, p, 5 * p)
            box(color, x, y + p, p, p)
            box(color, x, y + 4 * p, 3 * p, p)
        } else {
            box(color, x, y, p, 5 * p)
            box(color, x + 2 * p, y, p, 5 * p)
            box(color, x + p, y, p, p)
            box(color, x + p, y + 4 * p, p, p)
        }
    }
}

// A screen of its own, so the same in light and dark.
private val EMPTY = Color(0xFF10201A)
private val FILLED = Color(0xFF12402A)
private val BRIGHT = Color(0xFF7BF29A)
private val SOFT = Color(0xFF3FB86A)
private val FRONT = Color(0xFFD6FFE0)
