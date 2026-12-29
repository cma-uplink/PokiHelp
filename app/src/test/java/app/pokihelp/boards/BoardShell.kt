package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LocalTopBarEnd
import app.pokihelp.core.designsystem.components.LocalTopBarTabs
import app.pokihelp.core.designsystem.components.MoreAction
import app.pokihelp.core.designsystem.components.PixelNavItem
import app.pokihelp.core.designsystem.components.PixelNavigationBar
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.TopBarEnd
import app.pokihelp.core.designsystem.components.TopBarTabs
import app.pokihelp.core.designsystem.widthClassFor
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.MainTopBar
import app.pokihelp.ui.Routes
import app.pokihelp.ui.fillsWindow
import app.pokihelp.ui.isLowWindow

internal val NAV = listOf(
    PixelNavItem("Home", IconMeaning.Home), PixelNavItem("Dex", IconMeaning.Dex), PixelNavItem("Calc", IconMeaning.Calc),
    PixelNavItem("Teams", IconMeaning.Teams), PixelNavItem("Meta", IconMeaning.Meta),
)

/** One of the five tabs as the app shell draws it: top bar with the format pill, [content], bottom bar (or the rail with [rail]). [bars] false: without them, for the boards that leave the bar out. */
@Composable
internal fun TabPage(tab: BarTab, help: HelpTopic? = null, newsDot: Boolean = false, rail: Boolean = false, bars: Boolean = true, more: MoreAction? = null, content: @Composable () -> Unit) {
    val tabs = remember { TopBarTabs() }
    val end = remember { TopBarEnd() }
    val body: @Composable (Modifier) -> Unit = { m ->
        val low = isLowWindow(LocalWidthClass.current, LocalWindowHeight.current)
        CompositionLocalProvider(LocalTopBarTabs provides tabs.takeIf { low }, LocalTopBarEnd provides end) { Column(m) {
            MainTopBar(
                tab.name, BattleFormat.DOUBLES, "M-D", {}, tab, {}, {}, {}, foldTitles = BarTab.entries.map { it.name },
                whatsNewDot = newsDot, help = help, more = more, low = low, tabs = tabs.current, end = end.current,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            if (!rail && bars) BottomBar(tab)
        } }
    }
    InShell(TAB_ROUTES.getValue(tab), tab, rail) { body(Modifier.fillMaxSize()) }
}

private val TAB_ROUTES = mapOf(BarTab.Home to Routes.HOME, BarTab.Dex to Routes.DEX, BarTab.Calc to Routes.CALC, BarTab.Teams to Routes.TEAMS, BarTab.Meta to Routes.META)

/** [page] as wide as the app shell makes [route] beside the rail: the whole width only where the shell gives it, else one centred column. */
@Composable
internal fun InShell(route: String, tab: BarTab, rail: Boolean, page: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val widthClass = widthClassFor(maxWidth)
    val height = maxHeight
    CompositionLocalProvider(LocalWidthClass provides widthClass, LocalWindowHeight provides height) {
        Row(Modifier.fillMaxSize()) {
            if (rail) PixelNavigationRail(NAV, tab.ordinal, {})
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { Box((if (fillsWindow(route, widthClass, height)) Modifier else Modifier.widthIn(max = MaxContentWidth)).fillMaxSize()) { page() } }
        }
    }
}

/** A page pushed over Home as the shell draws it: [content] brings its own top bar; the bottom bar shows with [nav]. */
@Composable
internal fun PushedPage(nav: Boolean = true, tab: BarTab = BarTab.Home, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    if (nav) BottomBar(tab)
}

/** A page of its own beside the rail with [tab] lit, on a wide window. */
@Composable
internal fun WithRail(tab: BarTab, content: @Composable () -> Unit) = Row(Modifier.fillMaxSize()) { PixelNavigationRail(NAV, tab.ordinal, {}); Box(Modifier.weight(1f)) { content() } }

/** The bottom bar with [tab] lit, for a pushed page that draws its own top bar. */
@Composable
internal fun BottomBar(tab: BarTab) = PixelNavigationBar(NAV, tab.ordinal, {})
