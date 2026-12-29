package app.pokihelp.boards

import app.pokihelp.ui.BarTab
import app.pokihelp.ui.fillsWindow
import app.pokihelp.core.designsystem.MaxContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import app.pokihelp.core.designsystem.components.LocalTopBarEnd
import app.pokihelp.core.designsystem.components.TopBarEnd
import app.pokihelp.core.designsystem.components.TopBarHelp
import app.pokihelp.core.designsystem.components.LocalTopBarHelp
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.LocalWidthClass
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.components.LocalTopBarTitle
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.TopBarTitle
import app.pokihelp.ui.SubTopBar

/** A page opened from the Dex as the shell draws it: its bar with Back and [title] (null: the page's own; [bar] false: the page draws its header itself), and the tabs below or, with [rail], beside it. As wide as the shell lets [route] be. */
@Composable
internal fun DexSubPage(title: String? = null, rail: Boolean = false, bar: Boolean = true, tabs: Boolean = true, route: String? = null, content: @Composable () -> Unit) {
    val own = remember { TopBarTitle() }
    val help = remember { TopBarHelp() } // the "?" of the page itself
    val end = remember { TopBarEnd() }
    CompositionLocalProvider(
        LocalTopBarTitle provides own, LocalTopBarHelp provides help, LocalTopBarEnd provides end, LocalWidthClass provides if (rail) WidthClass.Expanded else WidthClass.Compact,
    ) {
        Row(Modifier.fillMaxSize()) {
            if (rail) PixelNavigationRail(NAV, 1, {})
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                Column(if (fillsWindow(route, LocalWidthClass.current, Dp.Infinity)) Modifier else Modifier.widthIn(max = MaxContentWidth)) {
                    if (bar) SubTopBar(title ?: own.current.orEmpty(), help.current, actions = { end.current?.invoke() }) {}
                    Box(Modifier.weight(1f)) { content() }
                    if (tabs && !rail) BottomBar(BarTab.Dex)
                }
            }
        }
    }
}
