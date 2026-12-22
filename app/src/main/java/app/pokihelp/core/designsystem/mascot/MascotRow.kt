package app.pokihelp.core.designsystem.mascot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.core.designsystem.Spacing

/**
 * [content] with the mascot spot at the row's end, [Spacing.sm] apart: the spot takes its own room and never covers the content.
 * It drops out, and [content] gets the whole row, under Off, in pro mode, or when the row is too narrow at this font scale
 * ([mascotSpotFits]). The column keeps the place under the row where the spot's bubble line goes.
 */
@Composable
fun MascotRow(
    cue: MascotCue, screen: MascotScreen, modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start, verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    val shown = mascotSpotShown()
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier) {
        val fits = shown && constraints.hasBoundedWidth && mascotSpotFits(maxWidth.value, fontScale)
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = verticalAlignment) {
                Row(Modifier.weight(1f), horizontalArrangement = horizontalArrangement, verticalAlignment = verticalAlignment, content = content)
                if (fits) MascotSpot(cue, screen, Modifier.padding(start = Spacing.sm))
            }
            // The spot's bubble line goes here, under its row, once MascotSpot's new API lands.
        }
    }
}
