package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** One sprite on the expanded line: where it sits ([value]), whose side ([above] the line or below), its art, and what TalkBack reads. */
@Immutable
data class WideMark(val value: Double, val above: Boolean, val spriteId: String?, val primaryType: String, val spoken: String, val shiny: Boolean = false)

/** The zoom steps: 1× is the least that keeps every sprite clear; more spreads the values further apart. */
private val WIDE_ZOOMS = listOf(1f, 2f, 3f, 4f)

/** One sprite's lane on the expanded line: a 48 dp target. */
private val WIDE_LANE = 48.dp

/** The compact chart's "open it bigger": a bare 48 dp expand glyph read as [spoken]. */
@Composable
fun ExpandLineButton(spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    PixelIconButton(PixelIcons.expand, spoken, onClick, modifier, boxed = false)

/**
 * A crowded sprite line opened in a tall sheet: the same line stretched so every sprite has its own 48 dp lane (scroll sideways,
 * − and + to spread it), [marks] above or below it, equal values stacked. It opens on [focus] (your own Pokémon), else on
 * [focusValue]. Tapping a sprite, or a row of the list under it, shows [detail] for it in the panel under the line; the list
 * ([listOrder], drawn by [listRow]) is the same order in full rows, for TalkBack and for reading. [caption] says whose side is
 * where; [direction] names the right end ("Moves first"); [status] says what is switched on. [zoneFrom] shades the line from that
 * value on (the KO zone). The title's "?" opens [help].
 */
@Composable
fun ExpandedLineSheet(
    title: String,
    help: HelpTopic,
    marks: List<WideMark>,
    reversed: Boolean,
    caption: String,
    direction: String,
    ticks: (lo: Double, hi: Double, maxTicks: Int) -> List<Double>,
    tickLabel: (Double) -> String,
    listOrder: List<Int>,
    onDismiss: () -> Unit,
    detail: @Composable ColumnScope.(index: Int) -> Unit,
    listRow: @Composable (index: Int, onTap: () -> Unit) -> Unit,
    focus: List<Int> = emptyList(),
    focusValue: Double? = null,
    status: String? = null,
    zoneFrom: Double? = null,
) = PixelBottomSheet(onDismiss, title = title, titleAction = { HelpButton(help, boxed = false) }) {
    var zoom by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    val selected = picked.takeIf { it in marks.indices }
    val page = rememberScrollState()
    val line = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.verticalScroll(page).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // One face: whose side is where, then the zoom buttons.
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            OneLineFit(caption, Modifier.weight(1f), color = dim)
            PixelIconButton(PixelIcons.minus, "Zoom out", { zoom-- }, enabled = zoom > 0, boxed = false)
            PixelIconButton(PixelIcons.plus, "Zoom in", { zoom++ }, enabled = zoom < WIDE_ZOOMS.lastIndex, boxed = false)
        }
        status?.let { OneLineFit("On: $it", color = dim) }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Text(direction, style = t.caption, color = dim, maxLines = 1, softWrap = false)
            PixelIcon(PixelIcons.chevronRight, null, tint = dim)
        }
        WideSpriteLine(marks, reversed, WIDE_ZOOMS[zoom], selected, { picked = it }, ticks, tickLabel, focus, focusValue, zoneFrom, line)
        PixelCard(
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            contentPadding = PaddingValues(12.dp), contentGap = 4.dp,
        ) {
            if (selected == null) Text("Tap a sprite to see what it means.", style = t.body, color = dim)
            else detail(selected)
        }
        SectionLabel("In order", Modifier.padding(top = Spacing.xs))
        Column {
            listOrder.forEachIndexed { i, index ->
                if (i > 0) PixelDivider()
                listRow(index) {
                    picked = index
                    // Back up to the line and its panel, which now explain this one.
                    scope.launch { if (reduced) page.scrollTo(0) else page.animateScrollTo(0) }
                }
            }
        }
    }
}

/** One line in [MaterialTheme.pokiType.body]: shrinks to the caption size, then ends in an ellipsis. */
@Composable
private fun OneLineFit(text: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified) = Text(
    text, modifier, style = MaterialTheme.pokiType.body, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize, maxFontSize = MaterialTheme.pokiType.body.fontSize, stepSize = 0.5.sp),
)

/**
 * The stretched line itself ([wideLineLayout]), in a sideways scroll: ticks and their numbers under the line (each only where it
 * clears the last), the zone from [zoneFrom] shaded, each value's 2 dp mark on the line, and the sprites in their lanes. It opens on
 * [focus] ([wideStartScroll]); a zoom keeps the column nearest the middle there; a pick out of view scrolls to it (a jump under
 * reduced motion). TalkBack reads the sprites from the right end, each as its [WideMark.spoken].
 */
@Composable
private fun WideSpriteLine(
    marks: List<WideMark>, reversed: Boolean, zoom: Float, selected: Int?, onSelect: (Int) -> Unit,
    ticks: (Double, Double, Int) -> List<Double>, tickLabel: (Double) -> String,
    focus: List<Int>, focusValue: Double?, zoneFrom: Double?, scroll: ScrollState,
) {
    if (marks.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val reduced = rememberReducedMotion()
        val viewport = maxWidth.value
        val lane = WIDE_LANE.value
        val lo = marks.minOf { it.value }
        val hi = marks.maxOf { it.value }
        val unit = if (hi > lo) ((viewport - lane) / (hi - lo)).toFloat() * zoom else 0f
        val layout = remember(marks, reversed, unit) { wideLineLayout(marks.map { it.value }, marks.map { it.above }, reversed, lane, unit) }
        val last = remember { arrayOfNulls<WideLayout>(1) } // the layout the scroll was last set for; not state, only read in the effect
        fun px(dp: Float): Int = with(density) { dp.dp.roundToPx() }
        LaunchedEffect(layout, viewport) {
            withFrameNanos { } // the new width is measured, so the scroll can reach it
            val prev = last[0]
            last[0] = layout
            val target = if (prev == null) {
                val span = layout.span(focus) ?: focusValue?.let { layout.xOf(it).let { x -> x to x } } ?: (layout.width / 2 to layout.width / 2)
                wideStartScroll(span.first, span.second, lane, layout.width, viewport)
            } else {
                val middle = with(density) { scroll.value.toDp().value } + viewport / 2
                (layout.columnX[prev.nearestColumn(middle)] - viewport / 2).coerceIn(0f, (layout.width - viewport).coerceAtLeast(0f))
            }
            scroll.scrollTo(px(target))
        }
        LaunchedEffect(selected) {
            val i = selected ?: return@LaunchedEffect
            withFrameNanos { }
            val at = with(density) { scroll.value.toDp().value }
            val to = wideRevealScroll(layout.x(i), lane, at, viewport, layout.width) ?: return@LaunchedEffect
            if (reduced) scroll.scrollTo(px(to)) else scroll.animateScrollTo(px(to), tween(250))
        }
        val sprite = Sprites.row
        val labelStyle = MaterialTheme.pokiType.numberDense
        val measurer = rememberTextMeasurer()
        val wide = remember(measurer, labelStyle) { measurer.measure("888%", labelStyle, maxLines = 1).size }
        val trackDp = (layout.width - lane).coerceAtLeast(1f)
        val maxTicks = (with(density) { trackDp.dp.toPx() } / (wide.width * 2f)).toInt().coerceAtLeast(1)
        val tickValues = remember(lo, hi, maxTicks) { ticks(lo, hi, maxTicks) }
        val labels = remember(tickValues, measurer, labelStyle) { tickValues.map { measurer.measure(tickLabel(it), labelStyle, maxLines = 1) } }
        val trackTop = WIDE_LANE * layout.aboveStacks + 4.dp
        val labelTop = trackTop + RulerLook.track + RulerLook.tickDrop + 2.dp
        val belowTop = labelTop + with(density) { wide.height.toDp() } + 4.dp
        val total = belowTop + WIDE_LANE * layout.belowStacks
        val outline = MaterialTheme.colorScheme.outline
        val trackFill = MaterialTheme.pokiColors.raisedFill
        val zoneFill = MaterialTheme.colorScheme.errorContainer
        val zoneInk = MaterialTheme.colorScheme.error
        val ink = MaterialTheme.colorScheme.onSurface
        val dim = MaterialTheme.colorScheme.onSurfaceVariant
        val pick = MaterialTheme.colorScheme.primary
        val pickFill = MaterialTheme.colorScheme.primaryContainer
        val columns = layout.columnX.size
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            Box(Modifier.width(layout.width.dp).height(total).semantics { isTraversalGroup = true }) {
                Canvas(Modifier.matchParentSize()) {
                    val b = PixelLines.outline.toPx().roundToInt().coerceAtLeast(1).toFloat()
                    val top = trackTop.toPx().roundToInt().toFloat()
                    val h = RulerLook.track.toPx().roundToInt().toFloat()
                    val left = if (columns > 1) lane.dp.toPx() / 2 else 0f
                    val right = if (columns > 1) size.width - lane.dp.toPx() / 2 else size.width
                    drawRect(outline, Offset(left - b, top - b), Size(right - left + 2 * b, h + 2 * b))
                    drawRect(trackFill, Offset(left, top), Size(right - left, h))
                    if (zoneFrom != null && hi >= zoneFrom) {
                        val zx = if (lo >= zoneFrom) (if (reversed) right else left) else layout.xOf(zoneFrom).dp.toPx()
                        val (zl, zr) = if (reversed) left to zx else zx to right
                        drawRect(zoneFill, Offset(zl, top), Size((zr - zl).coerceAtLeast(0f), h))
                        // The zone's start: a dashed mark up through the lanes, as on the card's ruler.
                        val d = 2.dp.toPx()
                        var dy = 0f
                        while (dy < top) {
                            drawRect(zoneInk.copy(alpha = 0.6f), Offset(zx - b, dy), Size(2 * b, minOf(d * 2, top - dy)))
                            dy += d * 4
                        }
                    }
                    val labelY = labelTop.toPx()
                    var lastRight = Float.NEGATIVE_INFINITY
                    tickValues.indices.sortedBy { layout.xOf(tickValues[it]) }.forEach { i ->
                        val tx = layout.xOf(tickValues[i]).dp.toPx().roundToInt().toFloat()
                        drawRect(outline, Offset(tx - b / 2, top + h), Size(b, b + RulerLook.tickDrop.toPx()))
                        val l = labels[i]
                        val lx = (tx - l.size.width / 2f).coerceIn(0f, (size.width - l.size.width).coerceAtLeast(0f))
                        if (lx >= lastRight + 2 * b) {
                            drawText(l, color = dim, topLeft = Offset(lx, labelY))
                            lastRight = lx + l.size.width
                        }
                    }
                    layout.columnX.forEach { x ->
                        val sx = x.dp.toPx().roundToInt().toFloat()
                        drawRect(ink, Offset(sx - b, top), Size(2 * b, h))
                    }
                }
                layout.spots.forEach { s ->
                    val m = marks[s.index]
                    val x = layout.x(s.index) - lane / 2
                    val y = if (s.above) trackTop - WIDE_LANE * (s.stack + 1) else belowTop + WIDE_LANE * s.stack
                    val isPicked = s.index == selected
                    Box(
                        Modifier.absoluteOffset { IntOffset(x.dp.roundToPx(), y.roundToPx()) }.size(WIDE_LANE)
                            .then(if (isPicked) Modifier.background(pickFill, PixelShapes.c4).pixelBorder(2.dp, pick, PixelShapes.c4) else Modifier)
                            .pixelClickable(role = Role.Button, onClickLabel = "Explain") { onSelect(s.index) }
                            .semantics {
                                contentDescription = m.spoken
                                this.selected = isPicked
                                // From the right end: who moves first (or hits hardest) is read first; yours before foes in a column.
                                traversalIndex = (columns - s.column).toFloat() + (if (s.above) 0f else 0.5f) + s.stack / 100f
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        SpriteSlot(m.spriteId, m.primaryType, sprite, shiny = m.shiny, contentDescription = null)
                    }
                }
            }
        }
    }
}
