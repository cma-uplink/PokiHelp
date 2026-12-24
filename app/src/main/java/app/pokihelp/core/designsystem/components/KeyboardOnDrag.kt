package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/** Whether a scroll of [deltaY] from [source] is the finger dragging the list (not a fling or code scrolling it). */
internal fun isFingerDrag(deltaY: Float, source: NestedScrollSource): Boolean = deltaY != 0f && source == NestedScrollSource.UserInput

/**
 * Item 25: dragging the results closes the keyboard, so what was found shows in full. Put it on the scrolling list (or a parent
 * of it). The field keeps its focus, so a tap on it brings the keyboard straight back. Only asks while the keyboard is up.
 */
@OptIn(ExperimentalLayoutApi::class)
fun Modifier.hideKeyboardOnDrag(): Modifier = composed {
    val keyboard by rememberUpdatedState(LocalSoftwareKeyboardController.current)
    val imeOpen by rememberUpdatedState(WindowInsets.isImeVisible)
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (imeOpen && isFingerDrag(available.y, source)) keyboard?.hide()
                return Offset.Zero
            }
        }
    }
    nestedScroll(connection)
}
