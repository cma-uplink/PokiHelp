package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.mascot.LocalMascotSetting
import app.pokihelp.core.designsystem.mascot.MascotSetting
import kotlin.math.roundToInt

/** How far a pull goes before letting go asks for new data: the height of the [RefreshSpot] it opens. */
private val REFRESH_PULL = 88.dp

/**
 * [content] with the [RefreshSpot] over it (Z9): a pull at the top of its list moves the content down with the finger and opens the spot,
 * which stays open while [refreshing]. The content keeps its size, so its list is never laid out again. Without the mascot where it is
 * switched off and in the Pro view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToRefresh(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    val open by remember(state) { derivedStateOf { state.distanceFraction > 0f } }
    val mascot = LocalMascotSetting.current != MascotSetting.OFF && !LocalProMode.current
    Layout(
        { Box { content() }; Box { if (open || refreshing) RefreshSpot(mascot = mascot) } },
        modifier.clipToBounds().pullToRefresh(refreshing, state, enabled = enabled, threshold = REFRESH_PULL, onRefresh = onRefresh),
    ) { (page, spot), k ->
        val p = page.measure(k)
        val s = spot.measure(Constraints(minWidth = p.width, maxWidth = p.width))
        layout(p.width, p.height) {
            val y = (s.height * state.distanceFraction.coerceIn(0f, 1f)).roundToInt()
            p.placeRelative(0, y)
            s.placeRelative(0, y - s.height)
        }
    }
}
