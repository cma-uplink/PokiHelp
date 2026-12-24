package app.pokihelp.core.designsystem

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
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

/** Whether cell ([col], [row]) is one of the [count] lowest Bayer levels of its row's 4-cell run: [count] of every 4 cells show. */
internal fun ditherRowShows(col: Int, row: Int, count: Int): Boolean {
    val base = (row and 3) * 4
    val level = BAYER_4[base + (col and 3)]
    return (0 until 4).count { BAYER_4[base + it] < level } < count
}

/** One hard dissolve frame: dither [frame], drawn as the revealed cells ([entering]) or as the not-yet-revealed rest. */
internal data class DissolveMask(val frame: Int, val entering: Boolean) {
    fun shows(col: Int, row: Int, frames: Int): Boolean = ditherCellVisible(col, row, frame, frames) == entering
}

/**
 * The mask for dissolve progress [p]: 0..1 entering, 1..2 exiting, null at exactly 1 (settled, no mask). Hard frames
 * 1..[frames] over each run, never a partial cell.
 */
internal fun dissolveMask(p: Float, frames: Int): DissolveMask? = when {
    p == 1f -> null
    p < 1f -> DissolveMask(ceil(p * frames).toInt(), entering = true)
    else -> DissolveMask(ceil((p - 1f) * frames).toInt(), entering = false)
}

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
    // composed (and drawn) until the dissolve ends, the job ExitTransition.KeepUntilTransitionsFinished would do.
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
    // Only the 4 frames change the mask: rebuild the cell path per frame, not per vsync.
    val mask = remember(progress) { derivedStateOf { dissolveMask(progress.value, frames) } }
    return drawWithCache {
        val m = mask.value ?: return@drawWithCache onDrawWithContent { drawContent() }
        val cell = PokiMotion.dissolveCellDp.dp.snapPx(density)
        // One path per frame and size, kept across screens: every push and pop of a same-size screen reuses it.
        val cells = dissolvePaths.get(DissolvePathKey(m, frames, size.width, size.height, cell)) { k -> dissolvePath(k) }
        onDrawWithContent { clipPath(cells) { this@onDrawWithContent.drawContent() } }
    }.graphicsLayer() // content recorded once; a new frame only redraws the clip
}

/** What one dissolve clip is built from: the frame's mask, the frame count and the screen size in whole cells. */
internal data class DissolvePathKey(val mask: DissolveMask, val frames: Int, val w: Float, val h: Float, val cell: Float)

/** Entering and exiting frames for a couple of screen sizes (rotation, split screen). */
private val dissolvePaths = KeyedCache<DissolvePathKey, Path>(capacity = 2 * 2 * PokiMotion.dissolveFrames)

/** The cells of [k]'s frame as one path, a rect per run of neighbouring shown cells in a row (the same area as a rect per cell). */
private fun dissolvePath(k: DissolvePathKey): Path {
    val paths = listOf(Path())
    for (row in 0 until ceil(k.h / k.cell).toInt()) {
        paths.addCellRow(ceil(k.w / k.cell).toInt(), k.cell, row * k.cell) { col -> if (k.mask.shows(col, row, k.frames)) 0 else -1 }
    }
    return paths[0]
}
