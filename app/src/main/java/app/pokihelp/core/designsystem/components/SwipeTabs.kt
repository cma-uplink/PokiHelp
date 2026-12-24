package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The tab a finished sideways swipe opens, or null to stay.
 *
 * [dragPx] is the finger's total sideways travel (positive = to the right) and [velocityPx] its speed at release, in px/s.
 * A swipe counts when it travels [distancePx], or when it is a flick of [flingPx] that travelled at least a third of that
 * in the same direction. Finger to the left opens the next tab; right-to-left layouts mirror that.
 */
internal fun swipeTabTarget(selected: Int, count: Int, dragPx: Float, velocityPx: Float, distancePx: Float, flingPx: Float, rtl: Boolean): Int? {
    if (count < 2 || dragPx == 0f) return null
    val far = abs(dragPx) >= distancePx
    val flick = abs(velocityPx) >= flingPx && abs(dragPx) >= distancePx / 3 && sign(velocityPx) == sign(dragPx)
    if (!far && !flick) return null
    val step = if (rtl) sign(dragPx).toInt() else -sign(dragPx).toInt()
    return (selected + step).takeIf { it in 0 until count }
}

/** How far the content follows the finger: a quarter of the travel, less at the first and last tab, never past [capPx]. */
internal fun swipeTabNudge(dragPx: Float, hasNext: Boolean, capPx: Float): Float =
    (dragPx * if (hasNext) 0.25f else 0.08f).coerceIn(-capPx, capPx)

/**
 * Swipe left or right on a tabbed screen's content to open the next or previous tab (owner, 0.19.3).
 * Children that move sideways themselves (sliders, side-scrolling rows, text selection) claim the drag first, so they keep working.
 * The content follows the finger a little and springs back; under reduced motion it stays still. A swipe that opens a tab
 * gives the same feedback as tapping it.
 *
 * With [motion] (the screen's [rememberTabMotion]) the nudge is drawn by [tabContent] on the tab content only, and a swipe that
 * opens a tab hands over to the new tab's step-in instead of springing back. Without it this modifier draws the nudge itself.
 */
fun Modifier.swipeTabs(count: Int, selected: Int, onSelect: (Int) -> Unit, enabled: Boolean = true, motion: TabMotion? = null): Modifier = composed {
    if (!enabled || count < 2) return@composed this
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduced = rememberReducedMotion()
    val fire by rememberUpdatedState(rememberFeedback()) // the same tick and blip as tapping a tab; follows the Haptics and Sounds settings
    val current by rememberUpdatedState(selected)
    val tabs by rememberUpdatedState(count)
    val select by rememberUpdatedState(onSelect)
    val own = remember { TabMotion() }
    val m = motion ?: own
    val scope = rememberCoroutineScope()
    this
        .pointerInput(rtl, reduced, m) {
            val tracker = VelocityTracker()
            var travel = 0f
            val fling = 600.dp.toPx()
            val cap = 40.dp.toPx()
            // [wait]: a swipe that opened a tab holds its nudge for the tab change, which stops it; if no change comes, it springs back anyway.
            val settle = { wait: Boolean ->
                m.settle?.cancel()
                m.settle = if (reduced || m.nudge == 0f) { m.nudge = 0f; null } else scope.launch {
                    if (wait) delay(PokiMotion.tabFadeMs.toLong())
                    animate(m.nudge, 0f) { v, _ -> m.nudge = v }
                }
            }
            detectHorizontalDragGestures(
                onDragStart = { travel = 0f; tracker.resetTracking(); m.settle?.cancel() },
                onDragEnd = {
                    val distance = maxOf(72.dp.toPx(), size.width * 0.28f) // read now: the width can change between swipes
                    val to = swipeTabTarget(current, tabs, travel, tracker.calculateVelocity().x, distance, fling, rtl)
                    if (to != null) { fire(Feedback.Select); select(to) }
                    // A shared motion hands the nudge to the new tab's step-in (rememberTabMotion stops it when the tab changes).
                    settle(to != null && motion != null)
                },
                onDragCancel = { settle(false) },
            ) { change, amount ->
                change.consume()
                travel += amount
                tracker.addPosition(change.uptimeMillis, change.position)
                if (!reduced) {
                    val next = swipeTabTarget(current, tabs, travel, 0f, 0f, Float.MAX_VALUE, rtl) != null
                    m.nudge = swipeTabNudge(travel, next, cap)
                }
            }
        }
        .then(if (motion == null) Modifier.graphicsLayer { translationX = m.nudge } else Modifier)
}
