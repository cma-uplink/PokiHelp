package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.pokiType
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

private val TAB_PAD = 16.dp

/** True when the tabs fit without scrolling: equal widths of the widest tab, or (scrollable) natural widths plus [edgePx] each side. */
internal fun tabsFit(availablePx: Float, naturalPx: List<Float>, scrollable: Boolean, edgePx: Float): Boolean = when {
    naturalPx.isEmpty() || availablePx.isInfinite() -> true
    scrollable -> naturalPx.sum() + 2 * edgePx <= availablePx
    else -> naturalPx.max() * naturalPx.size <= availablePx
}

/**
 * M3 tab row restyled: Silkscreen 16 labels, a square 4dp gold block under the selected tab, a 2dp outlineVariant rule.
 * The block wipes in over [PokiMotion.tabWipeFrames] hard frames (snaps under reduced motion); no sliding indicator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTabRow(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, scrollable: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val divider: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(2.dp).background(c.outlineVariant)) }
    val content: @Composable () -> Unit = {
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            val wipe by animateFloatAsState(
                if (on) 1f else 0f,
                if (reduced) snap() else tween(PokiMotion.tabWipeFrames * PokiMotion.tabWipeFrameMs, easing = PokiMotion.stepEasing(PokiMotion.tabWipeFrames)),
                label = "tabWipe",
            )
            Tab(
                selected = on, onClick = { onSelect(i) }, modifier = Modifier.height(48.dp),
                selectedContentColor = c.onSurface, unselectedContentColor = c.onSurfaceVariant,
            ) {
                // Underline is drawn, not a child: a fillMaxWidth child collapses in the scrollable row (unbounded width).
                Box(Modifier.height(48.dp).drawBehind {
                    val h = round(4.dp.toPx())
                    drawRect(c.primaryContainer, Offset(0f, size.height - h), Size(round(size.width * wipe), h))
                }) {
                    PixelText(t, Modifier.align(Alignment.Center).padding(vertical = 4.dp))
                }
            }
        }
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.pixel16
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val natural = tabs.map { with(density) { maxOf(48.dp.toPx(), measurer.measure(it.uppercase(), style, maxLines = 1).size.width + 2 * TAB_PAD.toPx()) } }
        val fits = tabsFit(if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY, natural, scrollable, with(density) { 16.dp.toPx() })
        CompositionLocalProvider(LocalRippleConfiguration provides null) { // no rounded ripple on pixel chrome
            if (!fits) ScrollingTabs(tabs, selected, onSelect, divider)
            else if (scrollable) PrimaryScrollableTabRow(selected, Modifier, containerColor = c.background, edgePadding = 16.dp, indicator = {}, divider = divider, tabs = content)
            else PrimaryTabRow(selected, Modifier, containerColor = c.background, indicator = {}, divider = divider, tabs = content)
        }
    }
}

/** Tabs at natural width in a horizontal scroll, the selected one kept in view; the underline is drawn per tab as in the M3 row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScrollingTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, divider: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val requesters = remember(tabs.size) { List(tabs.size) { BringIntoViewRequester() } }
    val scroll = rememberScrollState()
    val lefts = remember(tabs.size) { FloatArray(tabs.size) }
    val edge = with(LocalDensity.current) { 16.dp.toPx() }
    LaunchedEffect(selected) {
        // Reduced motion: jump (no animated scroll); otherwise bring the tab into view with the default scroll animation.
        if (reduced) {
            repeat(2) { withFrameNanos { } } // tab offsets are measured only after the first layout
            scroll.scrollTo((lefts.getOrElse(selected) { 0f } - edge).toInt().coerceAtLeast(0))
        } else requesters.getOrNull(selected)?.bringIntoView()
    }
    Column {
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 16.dp).selectableGroup()) {
            tabs.forEachIndexed { i, t ->
                val on = i == selected
                val wipe by animateFloatAsState(
                    if (on) 1f else 0f,
                    if (reduced) snap() else tween(PokiMotion.tabWipeFrames * PokiMotion.tabWipeFrameMs, easing = PokiMotion.stepEasing(PokiMotion.tabWipeFrames)),
                    label = "tabWipe",
                )
                Box(
                    Modifier.bringIntoViewRequester(requesters[i]).onGloballyPositioned { lefts[i] = it.positionInParent().x }.height(48.dp).widthIn(min = 48.dp)
                        .selectable(on, role = Role.Tab, onClick = { onSelect(i) })
                        .drawBehind {
                            val h = round(4.dp.toPx())
                            drawRect(c.primaryContainer, Offset(0f, size.height - h), Size(round(size.width * wipe), h))
                        }.padding(horizontal = TAB_PAD),
                    contentAlignment = Alignment.Center,
                ) { PixelText(t, color = if (on) c.onSurface else c.onSurfaceVariant) }
            }
        }
        divider()
    }
}

@Composable
internal fun PixelTabRowSamples() = Column(Modifier.padding(vertical = 16.dp)) {
    PixelTabRow(listOf("Stats", "Usage", "Moves"), 0, {})
    PixelTabRow(listOf("Stats", "Usage", "Counters", "Matchups", "Moves", "Abilities"), 3, {}, scrollable = true)
}

@Preview(showBackground = true) @Composable private fun TabsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelTabRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TabsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelTabRowSamples() } }
