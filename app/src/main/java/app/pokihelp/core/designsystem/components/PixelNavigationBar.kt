package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LabelSp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.scaledBy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.PokiNavAccents
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.art.VoxelArt
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.selectFeedback

/** Bar content height; the navigation-bar inset is added below it. */
private val BAR_HEIGHT = 64.dp
/** Border + gold trim + dark trim, 2dp each, on the edge that faces the content. */
private val TRIM = 6.dp
private val BAR_BOTTOM = 2.dp
private val ICON_TARGET = 32.dp
private const val ART_PX = 24
private val MIN_TOUCH = 48.dp

class PixelNavItem(val label: String, val icon: ImageVector, val accent: Color)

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

/**
 * Largest whole icon scale (at most [targetScale], at least 1) whose key (hop + icon above its [gapMin] empty rows + pedestal
 * above the feet + label) fits [availablePx]. [pk] is the pedestal scale. Scale 1 is the floor even if it does not fit.
 */
internal fun navIconScale(targetScale: Int, availablePx: Int, hopPx: Int, labelPx: Int, gapMin: Int, pk: Int): Int =
    (targetScale downTo 1).firstOrNull { navKeyHeightPx(it, gapMin, pk, hopPx) + labelPx <= availablePx } ?: 1

/** Height of a NavKey's icon box: hop + the icon above its [gap] empty rows + the 8-row pedestal less the 2 rows the feet sink in. */
internal fun navKeyHeightPx(scale: Int, gap: Int, pk: Int, hop: Int): Int = hop + (ART_PX - gap) * scale + 8 * pk - 2 * pk

@Composable
private fun labelSizes(items: List<PixelNavItem>): List<IntSize> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.label
    return items.map { measurer.measure(it.label.uppercase(), style, maxLines = 1).size }
}

/** Bar label sizes in px, biggest first; the bar steps down until its widest word fits a slot with gaps either side. */
private val NAV_LABEL_STEPS = listOf(14, 13, 12, 11)
private val NAV_LABEL_GAP = 4.dp

/** Index of the first label size whose widest word fits [slotPx] (slot already less the gaps); the smallest when none does. */
internal fun navLabelStep(widestPx: List<Int>, slotPx: Int): Int = firstFitting(widestPx, slotPx).let { if (it >= 0) it else widestPx.lastIndex }

/** Pedestal art scale: about 1dp per art pixel, whole pixels. */
internal fun pedestalScale(density: Float) = PixelArt.integerScale(PedestalSize.Medium.width, PedestalSize.Medium.width.toFloat(), density)

/** Compact voxel bottom bar: 64dp of wood (light) / indigo (dark) with gold trim; the bar colour also fills the nav-bar inset below. */
@Composable
fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.pokiType.label
    val styles = remember(base) { NAV_LABEL_STEPS.map { base.scaledBy(it / LabelSp) } }
    BoxWithConstraints(
        modifier.fillMaxWidth().drawBehind {
            val b = round(2.dp.toPx())
            drawRect(n.navBottom)
            drawRect(n.navTop, Offset.Zero, Size(size.width, round(BAR_HEIGHT.toPx() / 2f)))
            drawRect(n.navBorder, Offset.Zero, Size(size.width, b))
            drawRect(n.navTrim, Offset(0f, b), Size(size.width, b))
            drawRect(n.navTrimDark, Offset(0f, 2 * b), Size(size.width, b))
        }.windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
    ) {
        // Same style as rendered (PixelText upper-cases); measured in remember with every input as a key.
        val sizes = remember(items, styles, measurer) { styles.map { st -> items.map { measurer.measure(it.label.uppercase(), st, maxLines = 1).size } } }
        val slotPx = constraints.maxWidth / items.size - with(density) { (NAV_LABEL_GAP * 2).roundToPx() }
        val step = navLabelStep(sizes.map { s -> s.maxOf { it.width } }, slotPx)
        val labels = sizes[step]
        val labelStyle = styles[step]
        // Icons take the largest whole scale that fits 32dp and the height the label leaves (large text shrinks them a step, never clips).
        val iconScale = with(density) {
            navIconScale(
                PixelArt.integerScale(ART_PX, ICON_TARGET.value, density.density), (BAR_HEIGHT - TRIM - BAR_BOTTOM).roundToPx(),
                PokiMotion.navLiftDp.dp.roundToPx(), labels.maxOf { it.height }, items.minOf { VoxelArt.bottomGap(it.icon.name) }, pedestalScale(density.density),
            )
        }
        val widths = with(density) { navColumnWidths(constraints.maxWidth.toFloat(), labels.map { it.width.toFloat() }, MIN_TOUCH.toPx()) }
        Row(Modifier.fillMaxWidth().height(BAR_HEIGHT).padding(top = TRIM, bottom = BAR_BOTTOM).selectableGroup()) {
            items.forEachIndexed { i, item ->
                NavKey(item, i == selected, { onSelect(i) }, iconScale, Modifier.width(with(density) { widths[i].toDp() }).fillMaxHeight(), labelStyle)
            }
        }
    }
}

/** Side rail for Medium/Expanded widths: the same tabs, colours and keys, with the gold trim on its inner edge. */
@Composable
fun PixelNavigationRail(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    val density = LocalDensity.current
    val labels = labelSizes(items)
    val labelWidth = with(density) { labels.maxOf { it.width }.toDp() }
    BoxWithConstraints(
        modifier.fillMaxHeight()
            // The rail starts below the status bar so its icons stay on the page background; it still runs under the nav bar.
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Top))
            .drawBehind {
                val b = round(2.dp.toPx())
                val ltr = layoutDirection == LayoutDirection.Ltr
                // x measured from the inner (end) edge, mirrored for RTL.
                fun strip(fromEnd: Float, w: Float, c: Color) =
                    drawRect(c, Offset(if (ltr) size.width - fromEnd - w else fromEnd, 0f), Size(w, size.height))
                drawRect(n.navBottom)
                strip(0f, round(size.width / 2f), n.navTop)
                strip(0f, b, n.navBorder)
                strip(b, b, n.navTrim)
                strip(2 * b, b, n.navTrimDark)
            }
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Start))
            .padding(end = TRIM)
            .width(maxOf(80.dp, labelWidth + 16.dp)),
    ) {
        // Five keys share the height left after the 8dp column padding and gaps; a key that would not fit steps its icon down.
        val iconScale = with(density) {
            navIconScale(
                PixelArt.integerScale(ART_PX, ICON_TARGET.value, density.density), ((constraints.maxHeight - 48.dp.roundToPx()) / items.size),
                PokiMotion.navLiftDp.dp.roundToPx(), labels.maxOf { it.height }, items.minOf { VoxelArt.bottomGap(it.icon.name) }, pedestalScale(density.density),
            )
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()) // last resort: a key's 48dp minimum can still overflow
                .padding(vertical = 8.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEachIndexed { i, item -> NavKey(item, i == selected, { onSelect(i) }, iconScale, Modifier.fillMaxWidth()) }
        }
    }
}

/**
 * One tab, shared by the bar and the rail: voxel icon at [iconScale] physical px per art px, standing on its pedestal,
 * word below. Selected: accent pedestal, gold word, 4dp hop (no animation under reduced motion). No ripple.
 */
@Composable
fun NavKey(item: PixelNavItem, on: Boolean, onClick: () -> Unit, iconScale: Int, modifier: Modifier = Modifier, labelStyle: TextStyle = MaterialTheme.pokiType.label) {
    val n = MaterialTheme.pokiColors
    val density = LocalDensity.current
    val reduced = rememberReducedMotion()
    val fire = rememberFeedback()
    val spec = if (reduced) snap() else tween<Dp>(PokiMotion.navHopMs, easing = PokiMotion.stepEasing(PokiMotion.navHopSteps))
    val lift by animateDpAsState(if (on) PokiMotion.navLiftDp.dp else 0.dp, spec, label = "navLift")
    val top = if (on) item.accent else n.navPedestal
    val pedestal = remember(top) {
        SpriteSlotArt.pedestal(
            PedestalSize.Medium, top = top, side = lerp(top, Color.Black, 0.45f),
            highlight = if (on) lerp(item.accent, Color.White, 0.4f) else top,
        )
    }
    Column(
        modifier.heightIn(min = MIN_TOUCH).selectable(selected = on, interactionSource = null, indication = null, role = Role.Tab) {
            selectFeedback(on)?.let(fire); onClick()
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
    ) {
        with(density) {
            val pk = pedestalScale(density.density)
            val pedestalH = 8 * pk // the pedestal art is 8 rows
            val sink = 2 * pk // the icon's feet stand 2 rows into the pedestal's top face
            val iconPx = ART_PX * iconScale
            val gap = VoxelArt.bottomGap(item.icon.name) // empty art rows under the icon
            val gapPx = gap * iconScale
            Box(
                Modifier.height(navKeyHeightPx(iconScale, gap, pk, PokiMotion.navLiftDp.dp.roundToPx()).toDp()).alpha(if (on) 1f else 0.75f),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Image(rememberVectorPainter(pedestal), null, Modifier.size((PedestalSize.Medium.width * pk).toDp(), pedestalH.toDp()))
                Image(rememberVectorPainter(item.icon), null, Modifier.offset(y = (gapPx - pedestalH + sink).toDp() - lift).size(iconPx.toDp()))
            }
        }
        PixelText(item.label, style = labelStyle, color = if (on) n.navLabelActive else n.navLabel)
    }
}

private val sampleItems by lazy {
    listOf(
        PixelNavItem("Home", VoxelIcons.home, PokiNavAccents.home), PixelNavItem("Dex", VoxelIcons.dex, PokiNavAccents.dex),
        PixelNavItem("Calc", VoxelIcons.calc, PokiNavAccents.calc), PixelNavItem("Teams", VoxelIcons.teams, PokiNavAccents.teams),
        PixelNavItem("Meta", VoxelIcons.meta, PokiNavAccents.meta),
    )
}

@Composable
internal fun NavigationSamples() = Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    PixelNavigationBar(sampleItems, 0, {})
    Row { PixelNavigationRail(sampleItems, 2, {}, Modifier.height(480.dp)) }
}
