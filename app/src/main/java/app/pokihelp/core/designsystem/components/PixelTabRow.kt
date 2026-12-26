package app.pokihelp.core.designsystem.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import app.pokihelp.core.designsystem.art.PixelIcons
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.labelsFitPixel
import app.pokihelp.core.designsystem.tabLabel
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import kotlin.math.round
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.selectFeedback
import app.pokihelp.core.designsystem.unselectedInk

private val TAB_PAD = 16.dp
/** The least padding beside a tab's word before the row has to scroll. */
private val TAB_PAD_MIN = 6.dp
private val FADE = 16.dp

/** True when the tabs fit without scrolling: equal widths of the widest tab, or (scrollable) natural widths plus [edgePx] each side. */
internal fun tabsFit(availablePx: Float, naturalPx: List<Float>, scrollable: Boolean, edgePx: Float): Boolean = when {
    naturalPx.isEmpty() || availablePx.isInfinite() -> true
    scrollable -> naturalPx.sum() + 2 * edgePx <= availablePx
    else -> naturalPx.max() * naturalPx.size <= availablePx
}

/**
 * Widths that show every tab without scrolling when the full padding does not fit: each word plus an equal share of the
 * leftover width, or null (scroll) when that share is under [minPadPx] a side or a tab would be under [minTabPx].
 */
internal fun squeezedTabs(availablePx: Float, textPx: List<Float>, minPadPx: Float, minTabPx: Float = 0f): List<Float>? {
    if (textPx.isEmpty() || availablePx.isInfinite()) return null
    val share = (availablePx - textPx.sum()) / textPx.size
    return if (share < 2 * minPadPx || textPx.min() + share < minTabPx) null else textPx.map { it + share }
}

/**
 * M3 tab row restyled: the tag's words as written ([tabLabel]; the body face with tabular figures since UI audit A2), a square
 * 4dp ink block under the selected tab (A1: gold is only the primary button), a 1dp outlineVariant rule. Selected words are the
 * ink; unselected ones the ink at 70% ([unselectedInk], above 4.5:1).
 * The block moves at once (no wipe, no sliding indicator); screens fade their content in [PokiMotion.tabFadeMs].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTabRow(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, scrollable: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val divider: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(PixelLines.outline).background(c.outlineVariant)) }
    val fire = rememberFeedback()
    val content: @Composable () -> Unit = {
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            Tab(
                selected = on, onClick = { selectFeedback(on)?.let(fire); onSelect(i) }, modifier = Modifier.height(48.dp),
                selectedContentColor = c.onSurface, unselectedContentColor = unselectedInk(c.onSurface, c.background),
            ) {
                // Underline is drawn, not a child: a fillMaxWidth child collapses in the scrollable row (unbounded width).
                Box(Modifier.height(48.dp).drawBehind {
                    val h = round(4.dp.toPx())
                    if (on) drawRect(c.onSurface, Offset(0f, size.height - h), Size(size.width, h))
                }) {
                    val (shown, style) = tabLabelNow(t, tabs)
                    PixelText(shown, Modifier.align(Alignment.Center).padding(vertical = 4.dp), style = style, spokenText = t)
                }
            }
        }
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Measured as drawn (caps and Inter above 1.15x), so the fit and squeeze decisions match the labels.
    val groupPixel = labelsFitPixel(tabs) // one face for the whole row
    val labels = tabs.map { tabLabel(density.fontScale, PokiTypography.Default.tag, it, groupPixel) }
    BoxWithConstraints(modifier) {
        val textPx = labels.map { (shown, style) -> measurer.measure(shown, style, maxLines = 1).size.width.toFloat() }
        val natural = textPx.map { with(density) { maxOf(48.dp.toPx(), it + 2 * TAB_PAD.toPx()) } }
        val avail = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY
        val fits = tabsFit(avail, natural, scrollable, with(density) { 16.dp.toPx() })
        val squeezed = if (fits) null else squeezedTabs(avail, textPx, with(density) { TAB_PAD_MIN.toPx() }, with(density) { 48.dp.toPx() })
        CompositionLocalProvider(LocalRippleConfiguration provides null) { // no rounded ripple on pixel chrome
            if (squeezed != null) Column { PixelTabs(tabs, selected, onSelect, Modifier.fillMaxWidth()) { i -> Modifier.weight(squeezed[i]) }; divider() }
            else if (!fits) ScrollingTabs(tabs, natural, selected, onSelect, divider)
            else if (scrollable) PrimaryScrollableTabRow(selected, Modifier, containerColor = c.background, edgePadding = 16.dp, indicator = {}, divider = divider, tabs = content)
            else PrimaryTabRow(selected, Modifier, containerColor = c.background, indicator = {}, divider = divider, tabs = content)
        }
    }
}

/** Plain tabs in a row, 48dp tall; the underline is drawn per tab as in the M3 row. [item] sizes a tab and may add to it. */
@Composable
private fun PixelTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier, item: RowScope.(Int) -> Modifier) {
    val c = MaterialTheme.colorScheme
    val fire = rememberFeedback()
    Row(modifier.selectableGroup()) {
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            Box(
                item(i).height(48.dp).widthIn(min = 48.dp)
                    .selectable(on, role = Role.Tab, onClick = { selectFeedback(on)?.let(fire); onSelect(i) })
                    .drawBehind {
                        val h = round(4.dp.toPx())
                        if (on) drawRect(c.onSurface, Offset(0f, size.height - h), Size(size.width, h))
                    },
                contentAlignment = Alignment.Center,
            ) {
                val (shown, style) = tabLabelNow(t, tabs)
                PixelText(shown, style = style, color = if (on) c.onSurface else unselectedInk(c.onSurface, c.background), spokenText = t)
            }
        }
    }
}

/** Tabs at natural width in a horizontal scroll, the selected one kept in view. A chevron at the end says there are more. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScrollingTabs(tabs: List<String>, naturalPx: List<Float>, selected: Int, onSelect: (Int) -> Unit, divider: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val requesters = remember(tabs.size) { List(tabs.size) { BringIntoViewRequester() } }
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    LaunchedEffect(selected) {
        // Reduced motion: jump (no animated scroll) so the tab sits one 16dp edge from the left. The tab starts at
        // 16dp + the widths before it, so the target comes from the measured widths, with no wait for layout.
        if (reduced) scroll.scrollTo(naturalPx.take(selected).sum().toInt())
        else requesters.getOrNull(selected)?.bringIntoView()
    }
    Column {
        // The chevron sits beside the scroller, not over it, and a short fade ends the scroller, so no letter is sliced by
        // a hard edge and nothing hidden stays under the chevron.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                PixelTabs(tabs, selected, onSelect, Modifier.fillMaxWidth().horizontalScroll(scroll).padding(start = 16.dp)) { i ->
                    Modifier.bringIntoViewRequester(requesters[i]).width(with(density) { naturalPx[i].toDp() })
                }
                if (scroll.canScrollForward) Box(
                    Modifier.align(Alignment.CenterEnd).height(48.dp).width(FADE)
                        .background(Brush.horizontalGradient(listOf(c.background.copy(alpha = 0f), c.background))),
                )
            }
            // Always 28dp wide, so the scroller's width never changes as the chevron comes and goes.
            Box(Modifier.size(28.dp, 48.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                if (scroll.canScrollForward) PixelIcon(PixelIcons.chevronRight, null, tint = unselectedInk(c.onSurface, c.background))
            }
        }
        divider()
    }
}

/** [tabLabel] at the current font scale, from the unscaled tag (the theme's tag already carries the 1.15x chrome cap). */
@Composable
private fun tabLabelNow(t: String, tabs: List<String>): Pair<String, androidx.compose.ui.text.TextStyle> =
    tabLabel(LocalDensity.current.fontScale, PokiTypography.Default.tag, t, labelsFitPixel(tabs))

@Composable
internal fun PixelTabRowSamples() = Column(Modifier.padding(vertical = 16.dp)) {
    PixelTabRow(listOf("Stats", "Usage", "Moves"), 0, {})
    PixelTabRow(listOf("Stats", "Usage", "Counters", "Matchups", "Moves", "Abilities"), 3, {}, scrollable = true)
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun TabsNarrowLargeText() = PokiHelpTheme(darkTheme = false) { Surface { PixelTabRowSamples() } }
@Preview(showBackground = true) @Composable private fun TabsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelTabRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TabsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelTabRowSamples() } }
