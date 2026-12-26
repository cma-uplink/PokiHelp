package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.selection
import kotlinx.coroutines.withTimeoutOrNull

/** The eyebrow over a picker's pinned current choice. */
const val CHOSEN_EYEBROW = "Chosen"

/**
 * A picker's current choice, pinned over its list (wave 4, pattern 1): the [CHOSEN_EYEBROW] eyebrow, then one block in the app's
 * selection look (ink fill, corner notch) with [leading] art, the choice in [content] (given the muted colour that reads on the
 * ink), and a bare × that calls [onClear] (TalkBack: [clearSpoken]). No × when [onClear] is null (nothing to clear: the neutral
 * default is already chosen). The block itself is not a button: the choice is already made. TalkBack reads it as [spoken].
 */
@Composable
fun PinnedChoice(
    spoken: String, modifier: Modifier = Modifier, onClear: (() -> Unit)? = null, clearSpoken: String = "Clear",
    leading: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.(muted: Color) -> Unit,
) = Column(modifier.fillMaxWidth()) {
    SectionHeader(CHOSEN_EYEBROW)
    val pick = MaterialTheme.selection
    PixelSurface(Modifier.fillMaxWidth(), shape = PixelShapes.c4, color = pick.fill, contentColor = pick.content, shadow = 2.dp, role = null) {
        SelectedNotch(pick.notch)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 8.dp, end = if (onClear != null) 0.dp else 8.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = spoken },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) { content(pick.content.copy(alpha = 0.8f)) }
            if (onClear != null) PixelIconButton(PixelIcons.close, clearSpoken, onClear, boxed = false)
        }
    }
}

/**
 * A long press that adds to a row or tile without taking its tap, its scroll or the sheet's drag: nothing is taken until the press
 * has been held for the long-press time without moving past the touch slop and without a parent taking it. Then [onLongPress]
 * runs (with the long-press haptic) and the rest of the press is taken before the row's own click sees it, so the release is no
 * tap. Put it on the same element as the click (the modifier passed to a chip or a row), so TalkBack offers it as that element's
 * long-click action, named [label].
 */
@Composable
fun Modifier.longPressAction(label: String, onLongPress: () -> Unit): Modifier {
    val fire by rememberUpdatedState(rememberFeedback())
    val action by rememberUpdatedState(onLongPress)
    return this
        .semantics { onLongClick(label) { fire(Feedback.LongPress); action(); true } }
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
                fire(Feedback.LongPress)
                action()
                // Taken in the first pass, before the row's click (inside this element) sees the release: no tap follows.
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
}
