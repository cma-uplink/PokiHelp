package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.ceil
import kotlin.math.round
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest

/** Whole steps an opened tab takes to land: three, so it reads as pixel motion, not a smooth slide. */
internal const val TAB_STEPS = 3

/** How far off its place an opened tab starts: 8 dp a step. */
private val TabStepDistance = 24.dp

/**
 * Which side a newly opened tab steps in from: +1 the right, -1 the left, 0 for none. A later tab comes from the end side
 * (the right; the left in right-to-left layouts), an earlier one from the start side, so a swipe and its tab move one way.
 */
internal fun tabEnterSide(from: Int, to: Int, rtl: Boolean): Int = when {
    from == to -> 0
    (to > from) != rtl -> 1
    else -> -1
}

/** Where an opening tab is drawn: [offsetPx] sideways (whole pixels) and its [alpha]. */
internal data class TabFrame(val offsetPx: Float, val alpha: Float)

/**
 * The opening tab at [progress] (0 = just opened, 1 = in place), rounded up to whole steps of [TAB_STEPS]: it starts [startPx]
 * off on [side] at a quarter opacity and lands in three equal jumps.
 */
internal fun tabStepFrame(progress: Float, side: Int, startPx: Float): TabFrame {
    val q = if (progress <= 0f) 0f else if (progress >= 1f) 1f else ceil(progress * TAB_STEPS) / TAB_STEPS
    return TabFrame(round(side * startPx * (1f - q)) + 0f, 0.25f + 0.75f * q) // + 0f: never -0
}

/**
 * What a tabbed screen's content needs to move: the swipe's finger nudge ([Modifier.swipeTabs]) and the step-in of a newly
 * opened tab, drawn by [Modifier.tabContent]. One per screen, from [rememberTabMotion].
 */
@Stable
class TabMotion internal constructor() {
    /** The finger's nudge while a swipe is under way, px. */
    internal var nudge by mutableFloatStateOf(0f)
    internal var settle: Job? = null
    /** The opening tab's progress, 0..1; 1 = nothing moving. */
    internal var progress by mutableFloatStateOf(1f)
    internal var side = 0
    internal var startPx = 0f
    internal var shown = -1
    internal var run by mutableIntStateOf(0)

    /** The nudge's hand-off: a swipe that opened a tab stops springing back, so the new tab's step-in is the only motion. */
    internal fun stopNudge() { settle?.cancel(); settle = null; nudge = 0f }
}

/**
 * The [TabMotion] of a screen whose open tab is [selected]. When it changes (tap, swipe, or a jump from elsewhere) the new
 * tab steps in from the direction of travel; under reduced motion it just appears.
 */
@Composable
fun rememberTabMotion(selected: Int): TabMotion {
    val motion = remember { TabMotion() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduced = rememberReducedMotion()
    val startPx = with(LocalDensity.current) { TabStepDistance.toPx() }
    // Before the first frame of the new tab is drawn (side effects run ahead of layout and drawing), so it never flashes in place.
    SideEffect {
        val from = motion.shown
        motion.shown = selected
        if (from == -1 || from == selected) return@SideEffect
        motion.stopNudge()
        if (reduced) { motion.progress = 1f; return@SideEffect }
        motion.side = tabEnterSide(from, selected, rtl)
        motion.startPx = startPx
        motion.progress = 0f
        motion.run++
    }
    // Collected, not keyed on the run count: reading it here would recompose the whole screen a frame after every tab change.
    LaunchedEffect(motion, reduced) {
        if (reduced) { motion.progress = 1f; return@LaunchedEffect }
        snapshotFlow { motion.run }.collectLatest {
            if (motion.progress < 1f) animate(0f, 1f, animationSpec = tween(PokiMotion.tabFadeMs, easing = LinearEasing)) { v, _ -> motion.progress = v }
        }
    }
    return motion
}

/**
 * The tab-content wrapper of the six tabbed screens: put it on the open tab's content (a container, or each item of a lazy
 * list whose tab content is items). It draws the swipe nudge and the new tab's step-in; layout and scrolling are untouched,
 * so lazy lists stay lazy and a collapsing header above the tab items stays put.
 */
fun Modifier.tabContent(motion: TabMotion): Modifier = graphicsLayer {
    val f = tabStepFrame(motion.progress, motion.side, motion.startPx)
    translationX = round(motion.nudge) + f.offsetPx
    alpha = f.alpha
}
