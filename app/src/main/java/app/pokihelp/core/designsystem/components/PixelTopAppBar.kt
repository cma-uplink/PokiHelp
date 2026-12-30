package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.titleSteps

/** Index of the first (largest) style whose width fits [availablePx]; the last one when none fit. */
fun pickTitleStyleIndex(availablePx: Int, widthsPx: List<Int>): Int =
    widthsPx.indexOfFirst { it <= availablePx }.let { if (it < 0) widthsPx.lastIndex else it }

/** [help] adds an unboxed "?" before the [actions]; [onTitle] makes the title a button, named by its first part for TalkBack ("Rename"); without a [title], [titleEnd] stands in its place; [titleEnd] sits right after the title. M3 TopAppBar restyled: 56dp (60dp with large text), the page's colour, no elevation, optional title icon, the title as written, stepping down when it does not fit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTopAppBar(title: String?, modifier: Modifier = Modifier, titleIcon: IconMeaning? = null, navigationIcon: (@Composable () -> Unit)? = null, help: HelpTopic? = null, titleEnd: (@Composable () -> Unit)? = null, onTitleCut: ((Boolean) -> Unit)? = null, onTitle: Pair<String, () -> Unit>? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    TopAppBar(
        title = {
            // M3 puts the title 16dp in; in a narrow window the content starts earlier, so the title moves with it.
            if (title == null) titleEnd?.invoke()
            else Row(Modifier.offset(x = if (navigationIcon == null) screenPadding() - 16.dp else 0.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (titleEnd == null) Spacing.sm else pillGap())) {
                if (titleIcon != null) AppIcon(titleIcon, null, size = AppIconSize.header)
                val measurer = rememberTextMeasurer()
                val styles = MaterialTheme.pokiType.titleSteps
                val widths = remember(title, styles, measurer) { styles.map { measurer.measure(title, it).size.width } }
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    Text(
                        title, Modifier.then(if (onTitle != null) Modifier.pixelClickable(onClickLabel = onTitle.first, role = Role.Button, onClick = onTitle.second).padding(vertical = 13.dp) else Modifier).semantics { heading() },
                        style = styles[pickTitleStyleIndex(constraints.maxWidth, widths)], maxLines = 1, overflow = TextOverflow.Ellipsis,
                        onTextLayout = { onTitleCut?.invoke(it.hasVisualOverflow) },
                    )
                }
                titleEnd?.invoke() // e.g. the format pill: it sits beside the title, not among the actions
            }
        },
        modifier = modifier,
        navigationIcon = { navigationIcon?.invoke() },
        // The "?" comes first so the bar's last action keeps its place.
        actions = { if (help != null) TopBarHelpAction(help); actions() },
        expandedHeight = if (isLargeText()) 60.dp else Dense.topBar,
        // Status bar plus side cutouts and side nav bars (the M3 default ignores cutouts).
        windowInsets = SafeBarsInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, scrolledContainerColor = c.background, titleContentColor = c.onSurface, navigationIconContentColor = c.onSurface, actionIconContentColor = c.onSurface),
    )
}

/**
 * The top of a tab's page on a landscape phone (Z12): title, format pill, tabs and icons on one 48dp line over a soft rule, so that the
 * low screen keeps its rows. With large text it is as high as the tabs need.
 */
@Composable
fun OneLineTopBar(title: String, tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, tabsModifier: Modifier = Modifier, navigationIcon: (@Composable () -> Unit)? = null, titleEnd: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) =
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 47.dp).padding(start = if (navigationIcon == null) 16.dp else 4.dp, end = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            navigationIcon?.invoke()
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title, maxLines = 1, softWrap = false)
            titleEnd?.invoke()
            if (tabs.isEmpty()) Spacer(Modifier.weight(1f)) else PixelTabRow(tabs, selected, onSelect, tabsModifier.weight(1f), rule = false)
            Row(content = actions)
        }
        PixelDivider()
    }

/** The space between a top bar's title and its [SelectPill]. */
@Composable
internal fun pillGap(): Dp = if (isLargeText()) 4.dp else 12.dp

/**
 * The top bar's select pill ("Doubles · M-D ▾"): a raised 40dp c4 tile in a 48dp target, 10dp of padding (5dp with large text), 6dp to its
 * chevron. [spoken] is what TalkBack hears, [action] what a tap does.
 */
@Composable
fun SelectPill(text: String, onClick: () -> Unit, spoken: String, action: String, modifier: Modifier = Modifier, chevron: Boolean = true) = PixelSurface(
    modifier.semantics(mergeDescendants = true) { contentDescription = spoken; onClick(label = action) { onClick(); true } },
    shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = onClick, tileHeight = 40.dp,
) {
    Row(Modifier.align(Alignment.Center).padding(horizontal = if (isLargeText()) 5.dp else 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        PixelText(text, Modifier.clearAndSetSemantics {})
        if (chevron) PixelGlyph(Glyphs.chevronDown)
    }
}

/** News: an 8dp square in the value colour with a 1dp edge in the page's, at the top end of a 48dp icon target. */
@Composable
fun BoxScope.NewsDot() = Box(
    Modifier.align(Alignment.TopEnd).padding(top = 11.dp, end = 11.dp).size(10.dp).background(MaterialTheme.colorScheme.background).padding(1.dp).background(MaterialTheme.pokiColors.value),
)
