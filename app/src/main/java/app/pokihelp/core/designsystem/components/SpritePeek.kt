package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.withTimeoutOrNull

/** What TalkBack offers for a long press on a sprite tile: "double-tap and hold to Peek". */
const val PEEK_ACTION = "Peek"

/**
 * Opens the peek card for a sprite id, set once at the app root where the game data is known. Null (previews, tests, a screen
 * outside the app root) leaves every [SpriteSlot] without a long press.
 */
val LocalSpritePeek: ProvidableCompositionLocal<((spriteId: String) -> Unit)?> = staticCompositionLocalOf { null }

/**
 * A long press that leaves taps, scrolls and drags to the parents. It only watches the press: nothing is taken until the press
 * has been held for the long-press time without moving past the touch slop and without a parent taking it (a list scroll, a
 * sheet drag). Then [onPeek] runs and the rest of the press is taken, so the parent's click does not also fire on release.
 * TalkBack gets it as the long-click action [PEEK_ACTION].
 */
internal fun Modifier.peekOnLongPress(onPeek: () -> Unit): Modifier = this
    .semantics { onLongClick(PEEK_ACTION) { onPeek(); true } }
    .pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            val slop = viewConfiguration.touchSlop
            // Null when the timeout passed with the finger still down and still: that is the long press.
            val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var change: PointerInputChange?
                do {
                    change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                } while (change != null && change.pressed && !change.isConsumed && (change.position - down.position).getDistance() <= slop)
                true
            }
            if (ended != null) return@awaitEachGesture
            onPeek()
            // Taken in the main pass, before the parents see it: the release is no click and the list does not scroll.
            do {
                val event = awaitPointerEvent(PointerEventPass.Main)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
