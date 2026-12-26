package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Shadow
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.PixelCornerShape
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.navBarIsLight
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.WardekoIcons
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.selectFeedback
import kotlin.math.round

/** Bar content height; the navigation-bar inset is added below it. */
private val BAR_HEIGHT = 64.dp
/** From the top: 2dp gold trim, 1dp dark trim. */
private val TRIM_GOLD = 2.dp
private val TRIM_DARK = 1.dp
/** The rail's content edge: one ink rule (wave 3 item 9). */
private val RAIL_RULE = 1.dp
/** The lighter upper half of the bar runs down to here. */
private val TOP_HALF = 32.dp
/** Keys start this far below the bar's top edge. */
private val KEY_TOP = 5.dp
private val ICON = 32.dp
private val BAR_W = 30.dp
private val BAR_H = 4.dp
private val MIN_TOUCH = 48.dp

class PixelNavItem(val label: String, val meaning: IconMeaning)

/**
 * Bottom-bar column widths: equal when every label fits an equal share; otherwise each column gets its label width
 * (at least [minWidth]) plus an equal share of what is left, so no label clips. Equal again when even that cannot fit.
 */
fun navColumnWidths(rowWidth: Float, labelWidths: List<Float>, minWidth: Float): List<Float> {
    val equal = rowWidth / labelWidths.size
    if (labelWidths.all { it <= equal }) return List(labelWidths.size) { equal }
    val base = labelWidths.map { maxOf(it, minWidth) }
    val spare = rowWidth - base.sum()
    return if (spare < 0f) List(labelWidths.size) { equal } else base.map { it + spare / base.size }
}

/** Height of one key in dp: icon, 3dp gap, the 4dp bar pulled up 3dp (1dp of layout), 3dp gap, then the label line. */
internal fun navKeyHeightDp(labelLineDp: Float): Float = 32f + 3f + 1f + 3f + labelLineDp

enum class HorizontalEdge { Left, Right }

/** The rail edge that touches the content, where its ink rule sits: right in left-to-right, left in right-to-left. */
internal fun railTrimEdge(rtl: Boolean): HorizontalEdge = if (rtl) HorizontalEdge.Left else HorizontalEdge.Right

@Composable
private fun labelSizes(items: List<PixelNavItem>): List<IntSize> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.pixelTag
    return items.map { measurer.measure(it.label, style, maxLines = 1).size }
}

/** Bar label sizes in px, biggest first; the bar steps down until its widest word fits a slot with gaps either side. */
private val NAV_LABEL_STEPS = listOf(13, 12, 11)
private val NAV_LABEL_GAP = 4.dp

/** Index of the first label size whose widest word fits [slotPx] (slot already less the gaps); the smallest when none does. */
internal fun navLabelStep(widestPx: List<Int>, slotPx: Int): Int = firstFitting(widestPx, slotPx).let { if (it >= 0) it else widestPx.lastIndex }

/** Bottom bar: 64dp of parchment (light) / indigo (dark) with gold trim; the bar colour also fills the nav-bar inset below. */
@Composable
fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.pokiType.pixelTag
    val styles = remember(base) { NAV_LABEL_STEPS.map { base.scaledBy(it / LabelSp) } }
    BoxWithConstraints(
        modifier.fillMaxWidth().drawBehind {
            val gold = round(TRIM_GOLD.toPx()); val dark = round(TRIM_DARK.toPx())
            drawRect(n.navBottom)
            drawRect(n.navTop, Offset.Zero, Size(size.width, round(TOP_HALF.toPx())))
            drawRect(n.navTrim, Offset.Zero, Size(size.width, gold))
            drawRect(n.navTrimDark, Offset(0f, gold), Size(size.width, dark))
        }.windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
    ) {
        // Same style and text as rendered; measured in remember with every input as a key.
        val sizes = remember(items, styles, measurer) { styles.map { st -> items.map { measurer.measure(it.label, st, maxLines = 1).size } } }
        val slotPx = constraints.maxWidth / items.size - with(density) { (NAV_LABEL_GAP * 2).roundToPx() }
        val step = navLabelStep(sizes.map { s -> s.maxOf { it.width } }, slotPx)
        val labels = sizes[step]
        val labelStyle = styles[step]
        val widths = with(density) { navColumnWidths(constraints.maxWidth.toFloat(), labels.map { it.width.toFloat() }, MIN_TOUCH.toPx()) }
        // IntrinsicSize.Min caps the row at its tallest key: the bottom-bar slot's max height is the whole screen, and the keys'
        // fillMaxHeight would otherwise take all of it and leave the content no room.
        Row(Modifier.fillMaxWidth().heightIn(min = BAR_HEIGHT).height(IntrinsicSize.Min).padding(top = KEY_TOP).selectableGroup()) {
            items.forEachIndexed { i, item ->
                NavKey(item, i == selected, { onSelect(i) }, Modifier.width(with(density) { widths[i].toDp() }).fillMaxHeight(), labelStyle)
            }
        }
    }
}

/**
 * Side rail for Medium/Expanded widths (Q7): the same keys and colours. Wave 3 item 9: the edge that touches the content is a
 * 1dp rule in the outline ink, not gold, since gold is kept for the one primary action.
 */
@Composable
fun PixelNavigationRail(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    val rule = MaterialTheme.colorScheme.outline
    val density = LocalDensity.current
    val labels = labelSizes(items)
    val labelWidth = with(density) { labels.maxOf { it.width }.toDp() }
    Box(
        modifier.fillMaxHeight()
            // The rail starts below the status bar so its icons stay on the page background; it still runs under the nav bar.
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Top))
            .drawBehind {
                val w = round(RAIL_RULE.toPx()).coerceAtLeast(1f)
                val right = railTrimEdge(layoutDirection == LayoutDirection.Rtl) == HorizontalEdge.Right
                drawRect(n.navBottom)
                drawRect(rule, Offset(if (right) size.width - w else 0f, 0f), Size(w, size.height))
            }
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Start))
            .padding(end = RAIL_RULE)
            .width(maxOf(80.dp, labelWidth + 16.dp)),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()) // last resort: a key's 48dp minimum can still overflow
                .padding(vertical = 8.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The bar's face (the pixel tag), as measured above: the rail and the bar never differ.
            items.forEachIndexed { i, item -> NavKey(item, i == selected, { onSelect(i) }, Modifier.fillMaxWidth(), MaterialTheme.pokiType.pixelTag) }
        }
    }
}

/**
 * One tab, shared by the bar and the rail: the 16-px icon at 32dp (lit or unlit), a 30x4dp bar, the word. Lit (UI audit A7): a
 * 64x32dp pixel-cornered pill behind the icon (the pedestal fill with a 1dp edge in the active word's colour, M3's active
 * indicator in pixel form), the gold bar and the word in pixel bold ([navBoldShadow]); unlit: quiet bar and word. No hop or
 * fade. No ripple.
 */
@Composable
fun NavKey(item: PixelNavItem, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, labelStyle: TextStyle = MaterialTheme.pokiType.label) {
    val n = MaterialTheme.pokiColors
    val fire = rememberFeedback()
    Column(
        modifier.then(tourSpot(navTourSpot(item.meaning))).heightIn(min = MIN_TOUCH).selectable(selected = on, interactionSource = null, indication = null, role = Role.Tab) {
            selectFeedback(on)?.let(fire); onClick()
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
    ) {
        Box(contentAlignment = Alignment.Center) {
            // The pill: as wide as the column allows (a narrow column clamps it), the icon's height.
            if (on) Box(Modifier.width(PILL_W).height(ICON).background(n.navPedestal, PILL_SHAPE).pixelBorder(color = n.navLabelActive, shape = PILL_SHAPE))
            PixelImage(WardekoIcons.nav(item.meaning, lit = on, lightBar = n.navBarIsLight), ICON, null)
        }
        Spacer(Modifier.height(3.dp))
        // 1dp of layout; the 4dp bar is pulled up 3dp so it sits right under the icon.
        Spacer(
            Modifier.width(BAR_W).height(1.dp).wrapContentHeight(Alignment.Top, unbounded = true).height(BAR_H).offset(y = -(BAR_H - 1.dp))
                .background(if (on) n.navIndicator else n.navPedestal, PixelCornerShape(1.dp, 1)),
        )
        Spacer(Modifier.height(3.dp))
        val ink = if (on) n.navLabelActive else n.navLabel
        val px = with(LocalDensity.current) { labelStyle.fontSize.toPx() }
        PixelText(item.label, style = if (on) labelStyle.copy(shadow = navBoldShadow(ink, px)) else labelStyle, color = ink)
    }
}

/** The tabs the first-run tour points at (wave 3 item 15): Teams for Check gaps, Calc for the calc. */
internal fun navTourSpot(meaning: IconMeaning): TourSpot? = when (meaning) {
    IconMeaning.Teams -> TourSpot.Teams
    IconMeaning.Calc -> TourSpot.Calc
    else -> null
}

/** The active nav pill (UI audit A7, after M3's 64x32dp active indicator) and its pixel corners. */
private val PILL_W = 64.dp
private val PILL_SHAPE get() = PixelShapes.c6

/**
 * Pixel bold for the active word: the pixel face has one weight, so the word is drawn again one font pixel to the right (an
 * em is 11 font pixels), as pixel fonts are emboldened by hand. [fontPx] is the label's size in px.
 */
internal fun navBoldShadow(ink: Color, fontPx: Float): Shadow = Shadow(ink, Offset(navBoldOffsetPx(fontPx), 0f), 0f)

/** One font pixel at [fontPx]: an em of the pixel face is 11 of them; never under 1px. */
internal fun navBoldOffsetPx(fontPx: Float): Float = round(fontPx / 11f).coerceAtLeast(1f)

private val sampleItems by lazy {
    listOf(
        PixelNavItem("Home", IconMeaning.Home), PixelNavItem("Dex", IconMeaning.Dex), PixelNavItem("Calc", IconMeaning.Calc),
        PixelNavItem("Teams", IconMeaning.Teams), PixelNavItem("Meta", IconMeaning.Meta),
    )
}

@Composable
internal fun NavigationSamples() = Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    PixelNavigationBar(sampleItems, 0, {})
    Row { PixelNavigationRail(sampleItems, 2, {}, Modifier.height(480.dp)) }
}
