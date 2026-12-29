package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelNavItem
import app.pokihelp.core.designsystem.components.PixelNavigationBar
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.MainTopBar

internal val NAV = listOf(
    PixelNavItem("Home", IconMeaning.Home), PixelNavItem("Dex", IconMeaning.Dex), PixelNavItem("Calc", IconMeaning.Calc),
    PixelNavItem("Teams", IconMeaning.Teams), PixelNavItem("Meta", IconMeaning.Meta),
)

/** One of the five tabs as the app shell draws it: top bar with the format pill, [content], bottom bar (or the rail with [rail]). */
@Composable
internal fun TabPage(tab: BarTab, help: HelpTopic? = null, newsDot: Boolean = false, rail: Boolean = false, content: @Composable () -> Unit) {
    val body: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            MainTopBar(
                tab.name, BattleFormat.DOUBLES, "M-D", {}, tab, {}, {}, {}, foldTitles = BarTab.entries.map { it.name },
                whatsNewDot = newsDot, help = help,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            if (!rail) PixelNavigationBar(NAV, tab.ordinal, {})
        }
    }
    if (rail) Row(Modifier.fillMaxSize()) { PixelNavigationRail(NAV, tab.ordinal, {}); body(Modifier.weight(1f)) } else body(Modifier.fillMaxSize())
}

/** A page pushed over Home as the shell draws it: [content] brings its own top bar; the bottom bar shows with [nav]. */
@Composable
internal fun PushedPage(nav: Boolean = true, tab: BarTab = BarTab.Home, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    if (nav) PixelNavigationBar(NAV, tab.ordinal, {})
}
