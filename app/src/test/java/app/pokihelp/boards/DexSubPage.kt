package app.pokihelp.boards

import app.pokihelp.core.designsystem.components.TopBarHelp
import app.pokihelp.core.designsystem.components.LocalTopBarHelp
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.isNarrowWindow
import app.pokihelp.core.designsystem.widthClassFor
import app.pokihelp.core.designsystem.LocalWidthClass
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.LocalTopBarTitle
import app.pokihelp.core.designsystem.components.PixelNavItem
import app.pokihelp.core.designsystem.components.PixelNavigationBar
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.TopBarTitle
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.SubTopBar
import app.pokihelp.ui.TopBarNote
import app.pokihelp.ui.mayShowPageBeside
import app.pokihelp.ui.usesWholeWidth

private val TABS = listOf(
    PixelNavItem("Home", IconMeaning.Home), PixelNavItem("Dex", IconMeaning.Dex), PixelNavItem("Calc", IconMeaning.Calc),
    PixelNavItem("Teams", IconMeaning.Teams), PixelNavItem("Meta", IconMeaning.Meta),
)

/**
 * A page opened from a tab as the shell draws it: its bar with Back and [title] (its own title when the page sets one), and the tabs below or, with [rail],
 * beside it, [tab] lit. The window's size decides the width class, and [route] whether the page gets the whole width, by the shell's own rules.
 */
@Composable
internal fun DexSubPage(title: String? = null, rail: Boolean = false, tab: Int = 1, route: String? = null, content: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val widthClass = widthClassFor(maxWidth)
    val whole = usesWholeWidth(route) && mayShowPageBeside(widthClass, maxHeight)
    val own = remember { TopBarTitle() }
    val help = remember { TopBarHelp() } // the "?" of the page itself
    CompositionLocalProvider(
        LocalTopBarTitle provides own, LocalTopBarHelp provides help, LocalWidthClass provides widthClass, LocalWindowHeight provides maxHeight,
        LocalNarrowWindow provides isNarrowWindow(maxWidth),
    ) {
        Row(Modifier.fillMaxSize()) {
            if (rail) PixelNavigationRail(TABS, tab, {})
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                Column(if (whole) Modifier else Modifier.widthIn(max = MaxContentWidth)) {
                    SubTopBar(own.current ?: title.orEmpty(), help.current, actions = { TopBarNote(own.note) }) {}
                    Box(Modifier.weight(1f)) { content() }
                    if (!rail) PixelNavigationBar(TABS, tab, {})
                }
            }
        }
    }
}
