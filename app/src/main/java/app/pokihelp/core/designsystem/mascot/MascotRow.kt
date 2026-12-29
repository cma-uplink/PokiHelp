package app.pokihelp.core.designsystem.mascot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Spacing

/** True when a [MascotRow] [rowWidth] wide shows its spot: the mascot is on, pro mode is off, and the row has room at this font scale. */
@Composable
fun mascotRowFits(rowWidth: Dp, minContentDp: Float = MASCOT_CONTENT_MIN_DP): Boolean =
    mascotSpotShown() && mascotSpotFits(rowWidth.value, LocalDensity.current.fontScale, minContentDp)

/**
 * [content] with the mascot spot at the row's end, [Spacing.sm] apart: the spot takes its own room and never covers the content.
 * It drops out, and [content] gets the whole row, under Off, in pro mode, when the row is too narrow at this font scale
 * ([mascotRowFits], with [minContentDp] for the content), or while [cue] is null (the host's data isn't settled yet).
 * [state] is the host's ([rememberMascotState]); the spot's bubble line opens directly under the row, or with [bubbleOver] on top
 * of what follows, so nothing moves (give [modifier] a zIndex then). [onSpotShown] hears each cue
 * the spot actually showed.
 */
@Composable
fun MascotRow(
    cue: MascotCue?, state: MascotState, modifier: Modifier = Modifier, minContentDp: Float = MASCOT_CONTENT_MIN_DP,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start, verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    onSpotShown: ((MascotCue) -> Unit)? = null, bubbleOver: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        val fits = constraints.hasBoundedWidth && mascotRowFits(maxWidth, minContentDp)
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = verticalAlignment) {
                Row(Modifier.weight(1f), horizontalArrangement = horizontalArrangement, verticalAlignment = verticalAlignment, content = content)
                if (cue != null && fits) {
                    MascotSpot(cue, state, Modifier.padding(start = Spacing.sm))
                    onSpotShown?.let { heard -> LaunchedEffect(cue) { heard(cue) } }
                }
            }
            MascotBubbleLine(state, if (!bubbleOver) Modifier else Modifier.layout { m, k -> val p = m.measure(k); layout(p.width, 0) { p.placeRelative(0, 0) } })
        }
    }
}
