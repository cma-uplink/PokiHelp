package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.LocalTopBarHelp
import app.pokihelp.core.designsystem.components.LocalTopBarTitle
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.TopBarHelp
import app.pokihelp.core.designsystem.components.TopBarTitle
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.SubTopBar

/** A page opened from Teams as the shell draws it: its bar with Back, its own title and "?", and the tabs below ([bars]) or, with [rail], beside it. */
@Composable
internal fun TeamsSubPage(bars: Boolean = true, rail: Boolean = false, content: @Composable () -> Unit) {
    val title = remember { TopBarTitle() }
    val help = remember { TopBarHelp() }
    CompositionLocalProvider(LocalTopBarTitle provides title, LocalTopBarHelp provides help, LocalWidthClass provides if (rail) WidthClass.Expanded else WidthClass.Compact) {
        Row(Modifier.fillMaxSize()) {
            if (rail) PixelNavigationRail(NAV, BarTab.Teams.ordinal, {})
            Column(Modifier.weight(1f)) {
                SubTopBar(title.current.orEmpty(), help.current) {}
                Box(Modifier.weight(1f)) { content() }
                if (bars && !rail) BottomBar(BarTab.Teams)
            }
        }
    }
}
