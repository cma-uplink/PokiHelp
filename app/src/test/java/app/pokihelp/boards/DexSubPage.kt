package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.components.LocalTopBarEnd
import app.pokihelp.core.designsystem.components.LocalTopBarHelp
import app.pokihelp.core.designsystem.components.LocalTopBarTitle
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.SavedDataLine
import app.pokihelp.core.designsystem.components.TopBarEnd
import app.pokihelp.core.designsystem.components.TopBarHelp
import app.pokihelp.core.designsystem.components.TopBarTitle
import app.pokihelp.core.designsystem.isNarrowWindow
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.widthClassFor
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.SubTopBar
import app.pokihelp.ui.fillsWindow
import app.pokihelp.ui.showsLiveData

/**
 * A page opened from a tab as the shell draws it: its bar with Back and [title] (the page's own title comes first; [bar] false: the page draws its
 * header itself), and the tabs below or, with [rail], beside it, [tab] lit. The window's size decides the width class, and the shell's own rule how
 * wide [route] is.
 */
@Composable
internal fun DexSubPage(
    title: String? = null, rail: Boolean = false, bar: Boolean = true, tabs: Boolean = true, route: String? = null, tab: BarTab = BarTab.Dex, content: @Composable () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val widthClass = widthClassFor(maxWidth)
    val whole = fillsWindow(route, widthClass, maxHeight)
    val own = remember { TopBarTitle() }
    val help = remember { TopBarHelp() } // the "?" of the page itself
    val end = remember { TopBarEnd() }
    CompositionLocalProvider(
        LocalTopBarTitle provides own, LocalTopBarHelp provides help, LocalTopBarEnd provides end, LocalWidthClass provides widthClass, LocalWindowHeight provides maxHeight,
        LocalNarrowWindow provides isNarrowWindow(maxWidth),
    ) {
        Row(Modifier.fillMaxSize()) {
            if (rail) PixelNavigationRail(NAV, tab.ordinal, {})
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                Column(if (whole) Modifier else Modifier.widthIn(max = MaxContentWidth)) {
                    if (bar) SubTopBar(if (own.lost) "Wardeko" else own.current ?: title.orEmpty(), help.current, actions = { end.current?.invoke() }) {}
                    if (bar && !own.lost && showsLiveData(route)) SavedDataLine(Modifier.padding(horizontal = screenPadding()))
                    Box(Modifier.weight(1f)) { content() }
                    if (tabs && !rail) BottomBar(tab)
                }
            }
        }
    }
}
