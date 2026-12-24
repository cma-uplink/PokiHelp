package app.pokihelp.ui

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * Item 24: taps on the bottom-bar (or rail) tab that is already open. Each tab screen listens to its own route through [of] and
 * goes back to the top of its list. Nothing is kept for later: a tap while the screen isn't listening is simply dropped.
 */
class TabReselects {
    private val taps = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    fun tap(route: String) { taps.tryEmit(route) }

    fun of(route: String): Flow<Unit> = taps.filter { it == route }.map { }
}

/**
 * Whether a tap on [tapped] in the bar re-selects the open tab: it is the current route and that route is the tab's own root.
 * A tab copy pushed by a handoff (see [isPushedTabCopy]) still switches the standard way, which drops the copy.
 */
fun reselectsTab(current: String?, below: String?, tapped: String, tabRoutes: Set<String>): Boolean =
    current == tapped && !isPushedTabCopy(current, below, tabRoutes)
