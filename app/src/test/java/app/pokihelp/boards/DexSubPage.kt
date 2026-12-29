package app.pokihelp.boards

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
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.LocalTopBarTitle
import app.pokihelp.core.designsystem.components.PixelNavItem
import app.pokihelp.core.designsystem.components.PixelNavigationBar
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.TopBarTitle
import app.pokihelp.ui.SubTopBar

private val TABS = listOf(
    PixelNavItem("Home", IconMeaning.Home), PixelNavItem("Dex", IconMeaning.Dex), PixelNavItem("Calc", IconMeaning.Calc),
    PixelNavItem("Teams", IconMeaning.Teams), PixelNavItem("Meta", IconMeaning.Meta),
)

/** A page opened from the Dex as the shell draws it: its bar with Back and [title] (null: the page's own), and the tabs below or, with [rail], beside it. */
@Composable
internal fun DexSubPage(title: String? = null, rail: Boolean = false, content: @Composable () -> Unit) {
    val own = remember { TopBarTitle() }
    val help = remember { TopBarHelp() } // the "?" of the page itself
    CompositionLocalProvider(LocalTopBarTitle provides own, LocalTopBarHelp provides help, LocalWidthClass provides if (rail) WidthClass.Expanded else WidthClass.Compact) {
        Row(Modifier.fillMaxSize()) {
            if (rail) PixelNavigationRail(TABS, 1, {})
            Column(Modifier.weight(1f)) {
                SubTopBar(title ?: own.current.orEmpty(), null, help.current) {}
                Box(Modifier.weight(1f)) { content() }
                if (!rail) PixelNavigationBar(TABS, 1, {})
            }
        }
    }
}
