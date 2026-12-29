package app.pokihelp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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

/**
 * Screens with their own bar at the bottom: the page that builds a team, the battle tracker, and the two My Pokémon editors, whose draft a tap on
 * a tab would leave without asking. The slot editor asks for the same with [HideBottomBar].
 */
private val NO_BOTTOM_BAR = Routes.BUILD_PAGES + setOf(Routes.TRACKER, Routes.OWNED_BUILD, Routes.COLLECTION_ADD)

/** Whether [route] shows the bottom bar (or the rail): every tab, and every page opened from one but [NO_BOTTOM_BAR]. */
internal fun showsTabs(route: String?): Boolean = route !in NO_BOTTOM_BAR

/**
 * The tab lit in the bar on [route]: the tab itself, else the one the page was opened from. [stack]: the tabs in the back stack;
 * [last]: the tab shown last, which decides when a handoff put a second tab on top.
 */
internal fun litTab(route: String?, last: String?, stack: Collection<String>): String =
    route?.takeIf { it in tabRoutes } ?: last?.takeIf { it in stack } ?: stack.lastOrNull { it != Routes.HOME } ?: Routes.HOME

/** Counts the screens that take the whole window while they are open (see [TakeWholeWindow]). */
class WholeWindow { internal var by by mutableIntStateOf(0) }

val LocalWholeWindow = staticCompositionLocalOf<WholeWindow?> { null }

/** The page has the window to itself while this is on screen: no bar, no rail, no list beside it and no width cap (the slot editor). */
@Composable
fun TakeWholeWindow() {
    val window = LocalWholeWindow.current ?: return
    DisposableEffect(window) { window.by++; onDispose { window.by-- } }
}

/** Counts the screens that hide the bottom bar while they are open (see [HideBottomBar]). */
class BottomBarHidden { internal var by by mutableIntStateOf(0) }

val LocalBottomBarHidden = staticCompositionLocalOf<BottomBarHidden?> { null }

/** Hides the bottom bar while this is on screen: an editor over a page of the same route. A page beside a list leaves the rail alone. */
@Composable
fun HideBottomBar() {
    val bar = LocalBottomBarHidden.current
    if (bar != null && !LocalPageBeside.current) DisposableEffect(bar) { bar.by++; onDispose { bar.by-- } }
}
