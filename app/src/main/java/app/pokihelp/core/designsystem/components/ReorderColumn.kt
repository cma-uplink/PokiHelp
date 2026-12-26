package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** TalkBack's actions on a row of a [ReorderColumn]. */
const val MOVE_UP_ACTION = "Move up"
const val MOVE_DOWN_ACTION = "Move down"

/** How long the rows beside a dragged row take to slide into their new place (none under reduced motion). */
internal const val REORDER_SLIDE_MS = 150

/**
 * One drag frame of a [ReorderColumn]: the dragged row is at [pos] in [heights] (every row's height, in the order shown, with
 * [gap] between rows) and [dy] from its place. It takes a neighbour's place once its leading edge passes that neighbour's middle,
 * as often as the finger went. [ReorderStep.pos] is its new place, [ReorderStep.dy] its offset from there, and
 * [ReorderStep.crossed] the places it went through, in order (one haptic step each).
 */
internal fun reorderStep(heights: List<Int>, gap: Int, pos: Int, dy: Float): ReorderStep {
    val h = heights.toMutableList()
    var p = pos
    var d = dy
    val crossed = mutableListOf<Int>()
    while (true) {
        if (d > 0 && p < h.lastIndex && d > gap + h[p + 1] / 2f) {
            d -= h[p + 1] + gap; h.add(p + 1, h.removeAt(p)); p++; crossed += p
        } else if (d < 0 && p > 0 && -d > gap + h[p - 1] / 2f) {
            d += h[p - 1] + gap; h.add(p - 1, h.removeAt(p)); p--; crossed += p
        } else break
    }
    return ReorderStep(p, d, crossed)
}

internal data class ReorderStep(val pos: Int, val dy: Float, val crossed: List<Int>)

/** What TalkBack says after a row moves: "Iron Head, place 2 of 4". */
internal fun reorderSpoken(label: String, pos: Int, count: Int): String = "$label, place ${pos + 1} of $count"

/**
 * A short list the user puts in their own order: long press a row, drag it up or down, and the rows it passes slide out of its
 * way; letting go drops it there and calls [onMove] once (from, to: places in [keys]), so a screen with undo gets one step. A short
 * tap still reaches the row's own click, and a long press that does not move just puts the row back. Haptics: a long-press tick on
 * pick up and a step for each place crossed. Reduced motion: the rows jump instead of sliding.
 *
 * TalkBack: each row gets the actions [MOVE_UP_ACTION] / [MOVE_DOWN_ACTION] (where it can go) and its place as its state ("place 2
 * of 4"); a move is announced ("Iron Head, place 2 of 4"). [item] gets the row's [key], a Modifier to put on the row's one
 * TalkBack node (its clickable), and whether it is being dragged. [divider] goes between rows and stays put.
 * Rows that must not move (an empty move place) go outside, after the column.
 */
@Composable
fun <K : Any> ReorderColumn(
    keys: List<K>,
    onMove: (from: Int, to: Int) -> Unit,
    label: (K) -> String,
    modifier: Modifier = Modifier,
    divider: (@Composable () -> Unit)? = { PixelDivider() },
    item: @Composable (key: K, rowModifier: Modifier, dragging: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val fire = rememberFeedback()
    val reduced = rememberReducedMotion()
    val currentKeys by rememberUpdatedState(keys)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentLabel by rememberUpdatedState(label)
    // The order shown while a row is held; null at rest, when the caller's [keys] are shown.
    var dragOrder by remember { mutableStateOf<List<K>?>(null) }
    var dragged by remember { mutableStateOf<K?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var gapPx by remember { mutableIntStateOf(0) }
    var announced by remember { mutableStateOf<String?>(null) }
    val heights = remember { mutableStateMapOf<K, Int>() }
    val slide = remember { mutableStateMapOf<K, Float>() }
    val slideJobs = remember { HashMap<K, Job>() }

    fun slideFrom(k: K, from: Float) {
        slideJobs.remove(k)?.cancel()
        if (reduced || from == 0f) { slide.remove(k); return }
        slide[k] = from
        slideJobs[k] = scope.launch { animate(from, 0f, animationSpec = tween(REORDER_SLIDE_MS)) { v, _ -> slide[k] = v } }
    }

    fun commit(from: Int, to: Int) {
        val k = currentKeys[from]
        if (from != to) {
            currentOnMove(from, to)
            announced = reorderSpoken(currentLabel(k), to, currentKeys.size)
        }
    }

    val shown = dragOrder ?: keys
    Column(modifier) {
        shown.forEachIndexed { p, k ->
            key(k) {
                if (p > 0 && divider != null) Box(Modifier.onSizeChanged { gapPx = it.height }) { divider() }
                val isDragged = dragged == k
                val actions = buildList {
                    if (p > 0) add(CustomAccessibilityAction(MOVE_UP_ACTION) { commit(p, p - 1); true })
                    if (p < shown.lastIndex) add(CustomAccessibilityAction(MOVE_DOWN_ACTION) { commit(p, p + 1); true })
                }
                val place = "place ${p + 1} of ${shown.size}"
                val rowModifier = Modifier.semantics { customActions = actions; stateDescription = place }
                val look = MaterialTheme.pokiColors.cardFill
                val edge = MaterialTheme.colorScheme.outline
                Box(
                    Modifier.zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer { translationY = if (dragged == k) dragDy else slide[k] ?: 0f }
                        .onSizeChanged { heights[k] = it.height }
                        .then(if (isDragged) Modifier.background(look, PixelShapes.c2).pixelBorder(color = edge, shape = PixelShapes.c2) else Modifier)
                        .pointerInput(k) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val slop = viewConfiguration.touchSlop
                                // Null when the finger stayed down and still for the long-press time: pick the row up.
                                val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    var gone = false
                                    while (!gone) {
                                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                                        gone = change == null || !change.pressed || (change.position - down.position).getDistance() > slop
                                    }
                                    true
                                }
                                if (lifted != null || k !in currentKeys || currentKeys.size < 2) return@awaitEachGesture
                                slideJobs.remove(k)?.cancel(); slide.remove(k)
                                dragOrder = currentKeys
                                dragged = k
                                dragDy = 0f
                                fire(Feedback.LongPress)
                                // The rest of the press is the drag's: the row's click, the icons' tips and the page's scroll never see it.
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    val order = dragOrder
                                    if (change != null && change.pressed && order != null) {
                                        val at = order.indexOf(k)
                                        val step = reorderStep(order.map { heights[it] ?: 0 }, gapPx, at, dragDy + (change.position.y - change.previousPosition.y))
                                        if (step.crossed.isNotEmpty()) {
                                            val next = order.toMutableList()
                                            val draggedH = heights[k] ?: 0
                                            var from = at
                                            step.crossed.forEach { to ->
                                                val neighbour = next[to]
                                                next.add(to, next.removeAt(from))
                                                // The neighbour starts where it was and slides by the dragged row's height.
                                                slideFrom(neighbour, if (to > from) (draggedH + gapPx).toFloat() else -(draggedH + gapPx).toFloat())
                                                from = to
                                                fire(Feedback.Step)
                                            }
                                            dragOrder = next
                                        }
                                        dragDy = step.dy
                                    }
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                                val from = currentKeys.indexOf(k)
                                val to = dragOrder?.indexOf(k) ?: from
                                slideFrom(k, dragDy)
                                dragged = null
                                dragDy = 0f
                                if (from >= 0 && to >= 0) commit(from, to)
                                dragOrder = null
                            }
                        },
                ) { item(k, rowModifier, isDragged) }
            }
        }
        // Says where a row went, once, after a drag or a TalkBack action.
        announced?.let { Box(Modifier.size(1.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = it }) }
    }
}
