package app.pokihelp.core.designsystem.components

import app.pokihelp.core.data.TeamSlot
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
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
 * Opens the peek card for a sprite id, in the colours the held row shows (shiny or normal), with the set of the player's own team member when it is one. Set once at the app root where the game data is known. Null (previews, tests, a screen
 * outside the app root) leaves every [SpriteSlot] without a long press.
 */
val LocalSpritePeek: ProvidableCompositionLocal<((spriteId: String, shiny: Boolean, own: TeamSlot?) -> Unit)?> = staticCompositionLocalOf { null }

/** What TalkBack calls a long press on a row or its sprite, where it does something else than peek (a menu). */
val LocalLongPressName: ProvidableCompositionLocal<String> = staticCompositionLocalOf { PEEK_ACTION }

/**
 * A long press that leaves taps, scrolls and drags to the parents. It only watches the press: nothing is taken until the press
 * has been held for the long-press time without moving past the touch slop and without a parent taking it (a list scroll, a
 * sheet drag). Then [onPeek] runs and the rest of the press is taken, so the parent's click does not also fire on release.
 * TalkBack gets it as the long-click action [name].
 */
internal fun Modifier.peekOnLongPress(name: String = PEEK_ACTION, onPeek: () -> Unit): Modifier = this
    .semantics { onLongClick(name) { onPeek(); true } }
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
            // Item 22: a row and the sprite tile in it both watch the same press; only the first opens the card (one haptic).
            val first = down.uptimeMillis != lastPeekDown
            if (first) {
                lastPeekDown = down.uptimeMillis
                onPeek()
            }
            // Taken in the main pass, before the parents see it: the release is no click and the list does not scroll.
            do {
                val event = awaitPointerEvent(PointerEventPass.Main)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            if (first) lastPeekDown = -1L
        }
    }

/** The press holding an open peek or a type's name, by its down time, until its release: nested long presses (a row, its sprite, its type icons) open one thing. */
internal var lastPeekDown = -1L

/**
 * Item 22: a long press anywhere on a Pokémon row opens its peek card, with the same haptic as the sprite tile, and TalkBack
 * offers it as the row's long-click action [PEEK_ACTION]. The row's tap stays its own. Nothing without a peek host
 * ([LocalSpritePeek]) or a sprite. [shiny] is what the row's own sprite shows. Don't use it on a row whose long press already means something (a drag, "Compare as You").
 */
@Composable
fun Modifier.peekOnRow(spriteId: String?, shiny: Boolean = false): Modifier {
    val peek = LocalSpritePeek.current
    val fire by rememberUpdatedState(rememberFeedback())
    val latest by rememberUpdatedState(peek)
    val latestShiny by rememberUpdatedState(shiny)
    val name = LocalLongPressName.current
    val row = remember(spriteId, name) {
        if (spriteId == null) Modifier else Modifier.peekOnLongPress(name) { latest?.let { open -> fire(Feedback.LongPress); open(spriteId, latestShiny, null) } }
    }
    return if (peek == null || spriteId == null) this else this then row
}
