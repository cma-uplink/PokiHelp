package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalInspectionMode
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.abs
import kotlin.math.ceil

/** Blocks across a full bar: an empty-to-full fill takes ten steps of [PokiMotion.barBlockMs]. */
internal const val BAR_BLOCKS = 10

/** How many blocks a bar steps through from [from] to [to] (fractions of the bar): one per tenth crossed, at least one for any change. */
internal fun barSteps(from: Float, to: Float): Int =
    if (from == to) 0 else maxOf(1, ceil(abs(to - from) * BAR_BLOCKS - 1e-4f).toInt())

/**
 * The fill shown [elapsedMs] after a bar started moving from [from] to [to]: the first block at once (a slider drag answers
 * in the same frame), one more every [blockMs], and exactly [to] once the last block is lit.
 */
internal fun barFillAt(from: Float, to: Float, elapsedMs: Long, blockMs: Int = PokiMotion.barBlockMs): Float {
    val n = barSteps(from, to)
    if (n == 0) return to
    val lit = (elapsedMs.coerceAtLeast(0) / blockMs + 1).coerceAtMost(n.toLong()).toInt()
    return if (lit >= n) to else from + (to - from) * lit / n
}

/**
 * A bar's fill (0..1 of the bar) for drawing: it fills block by block the first time the bar shows, and steps to a new [target]
 * block by block. Read the returned function while drawing, so the steps only redraw the bar.
 *
 * "First time" is saved state: a bar that scrolls out of a lazy list and back, or comes back after a rotation or Back, keeps its
 * fill and does not run again; a bar that is new on screen (a tab opened, a screen pushed) fills. Reduced motion and previews
 * show the target at once.
 */
@Composable
internal fun rememberBarFill(target: Float): () -> Float {
    val still = rememberReducedMotion() || LocalInspectionMode.current
    // A plain saved flag, not state: setting it must not recompose the bar.
    val filled = rememberSaveable { booleanArrayOf(false) }
    val shown = remember { mutableFloatStateOf(if (filled[0] || still) target else 0f) }
    LaunchedEffect(target, still) {
        filled[0] = true
        val from = shown.floatValue
        if (still || from == target) { shown.floatValue = target; return@LaunchedEffect }
        var start = -1L
        while (true) {
            val now = withFrameMillis { it }
            if (start < 0) start = now
            val v = barFillAt(from, target, now - start)
            shown.floatValue = v
            if (v == target) break
        }
    }
    return if (still) ({ target }) else ({ shown.floatValue })
}
