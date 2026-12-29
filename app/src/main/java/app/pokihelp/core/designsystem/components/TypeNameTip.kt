package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import kotlinx.coroutines.delay

/** What a type icon's long-press tip says: the type's name as the chips write it ("fire" -> "Fire"). */
fun typeTipLabel(type: String): String = type.trim().lowercase().replaceFirstChar { it.uppercase() }

/** How long a tip stays up after the finger lifts. */
internal const val TYPE_TIP_MS = 1500L

/**
 * Where a tip of [popup] size sits for an [anchor] (window coordinates) in a [window]: centred above the anchor with [gap]
 * between, or below it when there is no room above; always kept inside the window's sides.
 */
internal fun tipPosition(anchor: IntRect, window: IntSize, popup: IntSize, gap: Int): IntOffset {
    val x = (anchor.left + (anchor.width - popup.width) / 2).coerceIn(0, (window.width - popup.width).coerceAtLeast(0))
    val above = anchor.top - gap - popup.height
    val y = if (above >= 0) above else (anchor.bottom + gap).coerceAtMost((window.height - popup.height).coerceAtLeast(0))
    return IntOffset(x, y)
}

/**
 * Calls [onLongPress] when the finger stays down (and within the touch slop) for the long-press time. It only watches: a
 * short tap still reaches the parent's click, and after a long press the rest of that gesture is taken so the parent does
 * not also see a tap.
 */
internal fun Modifier.longPressReveal(onLongPress: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val slop = viewConfiguration.touchSlop
        // Null when the time ran out with the finger still down and still: a long press.
        val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var gone = false
            while (!gone) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                gone = change == null || !change.pressed || (change.position - down.position).getDistance() > slop
            }
            true
        }
        if (lifted == null) {
            lastPeekDown = down.uptimeMillis // the row's own long press leaves this one to the icon
            onLongPress()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            lastPeekDown = -1L
        }
    }
}

/**
 * UI audit A3: the small tip a type icon shows on a long press, its type's name in the selection ink (cream words), above the
 * icon. It goes by itself after [TYPE_TIP_MS] or on a tap anywhere. Decorative for TalkBack: the name is already spoken beside
 * every type icon.
 */
@Composable
internal fun TypeNameTip(type: String, onDismiss: () -> Unit) = NameTip(typeTipLabel(type), onDismiss)

/** The same tip with any short [label]: a move's category on its small badge ([MoveCategorySymbol]). */
@Composable
internal fun NameTip(label: String, onDismiss: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(label) { delay(TYPE_TIP_MS); dismiss() }
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.roundToPx() }
    val position = object : PopupPositionProvider {
        override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
            tipPosition(anchorBounds, windowSize, popupContentSize, gap)
    }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = false)) {
        TipFace(label)
    }
}

/** The tip itself: the [label] on the selection ink. */
@Composable
internal fun TipFace(label: String, modifier: Modifier = Modifier) {
    val look = MaterialTheme.selection
    Box(
        modifier.heightIn(min = 32.dp).background(look.fill, PixelShapes.c4).padding(horizontal = 12.dp), contentAlignment = Alignment.Center,
    ) { Text(label, style = MaterialTheme.pokiType.label, color = look.content, maxLines = 1) }
}
