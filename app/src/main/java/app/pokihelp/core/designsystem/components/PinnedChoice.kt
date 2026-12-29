package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.selection
import kotlinx.coroutines.withTimeoutOrNull

/** The eyebrow over a picker's pinned current choice. */
const val CHOSEN_EYEBROW = "Chosen"

/**
 * A picker's current choice (wave 4, pattern 1): the [CHOSEN_EYEBROW] eyebrow, then its [SelectedRow] with [leading] art, the choice
 * in [content] (in the full colour of the ink row), its number in [trailing], and a bare × that calls [onClear]
 * (TalkBack: [clearSpoken]), [clearEnd] away from the row's end. [note] ends the eyebrow's line (whose numbers these are). No × when [onClear] is null.
 */
@Composable
fun PinnedChoice(
    spoken: String, modifier: Modifier = Modifier, onClear: (() -> Unit)? = null, clearSpoken: String = "Clear",
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, clearEnd: Dp = 0.dp, note: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) = Column(modifier.fillMaxWidth()) {
    SectionLabel(CHOSEN_EYEBROW, trailing = note)
    SelectedRow(
        spoken, onClear = onClear, clearSpoken = clearSpoken, minHeight = if (onClear != null) 63.dp else 0.dp, clearEnd = clearEnd,
        padding = PaddingValues(start = OUTSET, top = 7.dp, end = if (onClear != null) 8.dp else 16.dp, bottom = 8.dp), leading = leading, trailing = trailing,
    ) { content() }
}

/** How far the chosen row's block reaches past the list on both sides, so its content lines up with the rows. */
private val OUTSET = 8.dp

/**
 * The chosen row of a picker, in the app's selection look (ink fill, corner notch), 8dp wider than the list on both sides. It is a
 * button only with [onClick] (a list where every row is one); TalkBack reads it as [spoken].
 */
@Composable
fun SelectedRow(
    spoken: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClear: (() -> Unit)? = null, clearSpoken: String = "Clear",
    padding: PaddingValues = PaddingValues(start = OUTSET, top = 8.dp, end = 16.dp, bottom = 8.dp), minHeight: Dp = 0.dp, gap: Dp = 12.dp, lineGap: Dp = 2.dp, clearEnd: Dp = 0.dp,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.(muted: Color) -> Unit,
) {
    val pick = MaterialTheme.selection
    val wide = modifier.layout { measurable, constraints ->
        val out = OUTSET.roundToPx()
        val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + 2 * out, maxWidth = constraints.maxWidth + 2 * out))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-out, 0) }
    }
    val read = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken; selected = true }
    PixelSurface(
        if (onClick != null) wide.then(read) else wide, shape = PixelShapes.c4, color = pick.fill, contentColor = pick.content, onClick = onClick,
        role = if (onClick != null) Role.Button else null,
    ) {
        SelectedNotch(pick.notch)
        Row(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(end = clearEnd), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).then(if (onClick == null) read else Modifier.clearAndSetSemantics {}).padding(padding),
                horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(lineGap)) { content(pick.content.copy(alpha = 0.8f)) }
                trailing?.invoke()
            }
            if (onClear != null) PixelIconButton(PixelIcons.close, clearSpoken, onClear, boxed = false, iconSize = Dense.glyph)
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
