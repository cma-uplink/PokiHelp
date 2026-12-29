package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LargeTextFrom
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.selectFeedback
import app.pokihelp.core.designsystem.snapPx
import app.pokihelp.core.designsystem.tabLabel
import kotlin.math.roundToInt

/** The mark under the chosen tab. */
private val TAB_MARK = 3.dp

/** The room at both ends of a row whose tabs are as wide as their words. */
private val TAB_EDGE = 8.dp

/** The least room between two words. */
private val TAB_GAP = 8.dp

/** Up to this many tabs share the row in equal parts when their words fit. */
private const val EQUAL_TABS = 4

/** A tab row's height with its rule: 48dp, 56dp with large text. */
internal fun tabRowHeight(fontScale: Float): Dp = if (fontScale > LargeTextFrom) 56.dp else 48.dp

/** What a tab row shows: the [shown] tabs in order, whether they are [equal]ly wide, and how many wait behind "+N ▾". */
internal data class TabPlan(val shown: List<Int>, val equal: Boolean, val hidden: Int)

/**
 * The plan for words of [textPx] on a row of [availablePx]: up to four tabs in equal parts when each word has [gapPx] around it; else
 * every tab as wide as its word ([minPx] at least), spread over the row less [edgePx] at each end; else the first ones that fit with
 * room for the "+N ▾" of [morePx]. The [selected] tab is always one of them: it takes the last place when it would be hidden.
 */
internal fun tabPlan(availablePx: Float, textPx: List<Float>, selected: Int, minPx: Float, gapPx: Float, edgePx: Float, morePx: Float): TabPlan {
    val all = textPx.indices.toList()
    if (textPx.isEmpty() || availablePx.isInfinite()) return TabPlan(all, equal = false, hidden = 0)
    if (textPx.size <= EQUAL_TABS && textPx.all { it + gapPx <= availablePx / textPx.size }) return TabPlan(all, equal = true, hidden = 0)
    val width = textPx.map { maxOf(it, minPx) }
    val room = availablePx - 2 * edgePx
    fun need(tabs: List<Int>, extra: Float = 0f) = tabs.sumOf { width[it].toDouble() } + gapPx * (tabs.size - 1) + extra
    if (need(all) <= room) return TabPlan(all, equal = false, hidden = 0)
    var n = all.size - 1
    while (n > 1) {
        val first = all.take(n)
        val shown = if (selected in first || selected !in all) first else first.dropLast(1) + selected
        if (need(shown, gapPx + maxOf(morePx, minPx)) <= room) return TabPlan(shown, equal = false, hidden = all.size - n)
        n--
    }
    return TabPlan(listOf(selected.coerceIn(textPx.indices)), equal = false, hidden = all.size - 1)
}

/**
 * Tabs over a 1dp soft rule: the tag's words as written, the chosen one in ink with a 3dp ink mark as wide as its word, the others in
 * soft ink. All tabs are always on the row ([tabPlan]); only when large text leaves no room do the last ones wait behind "+N ▾",
 * which opens them as a list. [gap]: on a wide page the tabs start 24dp in with this much between them. [rule] false: the bar the tabs stand in draws the line. The mark moves at once; screens fade their content in [app.pokihelp.core.designsystem.PokiMotion.tabFadeMs].
 */
@Composable
fun PixelTabRow(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, rule: Boolean = true, gap: Dp? = null) {
    val c = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labels = tabs.map { tabLabel(density.fontScale, PokiTypography.Default.tag, it) }
    val height = tabRowHeight(density.fontScale)
    var open by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().background(c.background)) {
            // The rule is the row's own last line, under the mark.
            if (rule) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(PixelLines.outline).background(c.outlineVariant))
            fun wide(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1).size.width.toFloat()
            val textPx = labels.map { (shown, style) -> wide(shown, style) }
            val plan = with(density) {
                val more = labels.firstOrNull()?.let { wide("+${tabs.size}", it.second) + 16.dp.toPx() } ?: 0f
                tabPlan(if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY, textPx, selected, 48.dp.toPx(), TAB_GAP.toPx(), TAB_EDGE.toPx(), more)
            }
            Row(
                Modifier.fillMaxWidth().height(height).padding(horizontal = if (gap != null) 24.dp else if (plan.equal) 0.dp else TAB_EDGE).selectableGroup(),
                horizontalArrangement = if (gap != null) Arrangement.spacedBy(gap) else Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                plan.shown.forEach { i ->
                    PixelTab(labels[i].first, tabs[i], labels[i].second, i == selected, { onSelect(i) }, (if (plan.equal) Modifier.weight(1f) else Modifier.widthIn(min = 48.dp)).fillMaxHeight())
                }
                if (plan.hidden > 0) Row(
                    Modifier.widthIn(min = 48.dp).fillMaxHeight().pixelClickable(role = Role.Button) { open = true }
                        .semantics(mergeDescendants = true) { contentDescription = "${plan.hidden} more ${if (plan.hidden == 1) "tab" else "tabs"}, opens list" },
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("+${plan.hidden}", style = labels[0].second, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
                    PixelGlyph(Glyphs.chevronDown, tint = c.onSurfaceVariant)
                }
            }
        }
    }
    if (open) OptionsDialog("Tabs", tabs.mapIndexed { i, t -> FilterOption(t, i == selected, { open = false; onSelect(i) }) }, single = true, onDismiss = { open = false })
}

/** A page's tabs for the shell to draw in the top bar: on a landscape phone title and tabs share one line ([OneLineTopBar]). */
class TopBarTabs {
    class Tabs(val labels: List<String>, val selected: Int, val onSelect: (Int) -> Unit)
    var current: Tabs? by mutableStateOf(null)
        internal set
}

/** Null where each page draws its own tab row: everywhere but on a landscape phone. */
val LocalTopBarTabs = staticCompositionLocalOf<TopBarTabs?> { null }

/** A tab page's own tabs: the [PixelTabRow], or nothing where the top bar draws them. */
@Composable
fun PageTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val bar = LocalTopBarTabs.current ?: return PixelTabRow(tabs, selected, onSelect)
    val select by rememberUpdatedState(onSelect)
    DisposableEffect(bar, tabs, selected) {
        val mine = TopBarTabs.Tabs(tabs, selected) { select(it) }
        bar.current = mine
        onDispose { if (bar.current === mine) bar.current = null }
    }
}

@Composable
private fun PixelTab(shown: String, spoken: String, style: TextStyle, on: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val fire = rememberFeedback()
    Box(modifier.selectable(on, role = Role.Tab, onClick = { selectFeedback(on)?.let(fire); onClick() }), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxHeight().tabMark(if (on) c.onSurface else Color.Transparent), contentAlignment = Alignment.Center) {
            PixelText(shown, style = style, color = if (on) c.onSurface else c.onSurfaceVariant, spokenText = spoken)
        }
    }
}

private fun Modifier.tabMark(color: Color): Modifier = drawBehind {
    val h = TAB_MARK.snapPx(density)
    // The mark belongs to the 48dp of the words: in the taller row of large text it stands above the rule.
    val up = ((size.height - 48.dp.toPx()) / 2).roundToInt().coerceAtLeast(0)
    drawRect(color, Offset(0f, size.height - h - up), Size(size.width, h))
}
