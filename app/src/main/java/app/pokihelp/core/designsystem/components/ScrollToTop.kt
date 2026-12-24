package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.flow.Flow

/** Whether a list is at its very top: the first item, not scrolled into. */
fun atTop(firstVisibleIndex: Int, firstVisibleOffset: Int): Boolean = firstVisibleIndex == 0 && firstVisibleOffset == 0

/**
 * Item 24: each time [requests] fires (the open bottom-bar tab tapped again) the list goes back to its top, gliding unless
 * reduced motion is on. [state] is read when the tap comes, so a screen that swaps lists per tab passes the shown one.
 */
@Composable
fun ScrollToTopOn(requests: Flow<Unit>, state: LazyListState) {
    val reduced = rememberReducedMotion()
    val current by rememberUpdatedState(state)
    LaunchedEffect(requests) {
        requests.collect { if (reduced) current.scrollToItem(0) else current.animateScrollToItem(0) }
    }
}

/** [ScrollToTopOn] for a grid. [onAtTop] runs instead when the grid is already at its top (Dex focuses its search). */
@Composable
fun ScrollToTopOn(requests: Flow<Unit>, state: LazyGridState, onAtTop: suspend () -> Unit = {}) {
    val reduced = rememberReducedMotion()
    val current by rememberUpdatedState(state)
    val atTopAction by rememberUpdatedState(onAtTop)
    LaunchedEffect(requests) {
        requests.collect {
            val g = current
            when {
                atTop(g.firstVisibleItemIndex, g.firstVisibleItemScrollOffset) -> atTopAction()
                reduced -> g.scrollToItem(0)
                else -> g.animateScrollToItem(0)
            }
        }
    }
}

/** [ScrollToTopOn] for a plain scrolling column. */
@Composable
fun ScrollToTopOn(requests: Flow<Unit>, state: ScrollState) {
    val reduced = rememberReducedMotion()
    val current by rememberUpdatedState(state)
    LaunchedEffect(requests) {
        requests.collect { if (reduced) current.scrollTo(0) else current.animateScrollTo(0) }
    }
}
