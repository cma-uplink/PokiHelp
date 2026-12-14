package app.pokihelp.core.designsystem

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** 4x4 ordered-dither (Bayer) levels, row by row. */
private val BAYER_4 = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

/**
 * Whether cell ([col], [row]) of the incoming screen shows on [frame] of [frames]: 0 = before the first frame (none),
 * [frames] = the last (all). Each frame adds 16 / [frames] Bayer levels, so the visible set only grows.
 */
fun ditherCellVisible(col: Int, row: Int, frame: Int, frames: Int): Boolean =
    BAYER_4[(row and 3) * 4 + (col and 3)] < frame * 16 / frames

/**
 * Pixel dissolve (spec §4), driven by this NavHost destination's own enter/exit transition: 8dp cells (whole pixels),
 * 4 frames of 40ms. An entering screen draws the cells revealed so far; an exiting screen draws the cells not yet
 * revealed, so the two always tile the frame whatever their z-order (NavHost draws a pop with the old screen on top).
 * [enabled] false or reduced motion: no mask and no added time.
 */
@Composable
fun Modifier.pixelDissolve(scope: AnimatedVisibilityScope, enabled: Boolean): Modifier {
    val on = enabled && !rememberReducedMotion()
    val frames = PokiMotion.dissolveFrames
    // 0 = entering, nothing shown yet; 1 = settled; 2 = exited, nothing left. The exiting screen's 1 -> 2 run keeps it
    // composed (and drawn) until the dissolve ends, the job ExitTransition.KeepUntilTransitionsFinished used to do.
    val progress = scope.transition.animateFloat(
        transitionSpec = { if (on) tween(frames * PokiMotion.dissolveFrameMs, easing = LinearEasing) else snap() },
        label = "pixelDissolve",
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> 2f
        }
    }
    if (!on) return this
    return drawWithContent {
        val p = progress.value
        if (p == 1f) { drawContent(); return@drawWithContent }
        val entering = p < 1f
        // Hard frames: 1..frames over the run, never a partial cell.
        val frame = ceil((if (entering) p else p - 1f) * frames).toInt()
        val cell = PokiMotion.dissolveCellDp.dp.snapPx(density)
        val cells = Path()
        for (row in 0 until ceil(size.height / cell).toInt()) for (col in 0 until ceil(size.width / cell).toInt()) {
            if (ditherCellVisible(col, row, frame, frames) == entering) {
                cells.addRect(Rect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell))
            }
        }
        clipPath(cells) { this@drawWithContent.drawContent() }
    }
}
