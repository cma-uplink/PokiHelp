package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import kotlin.math.ceil
import kotlin.math.roundToInt

/** One Pokémon on the damage line: its [key] (handed back on a tap), name, sprite and type, and its average damage in % of the target's HP. */
@Immutable
data class LineMark(val key: String, val name: String, val spriteId: String?, val type: String, val percent: Double)

/** The small line ends at this much damage; more stands at its end. */
const val DAMAGE_LINE_MAX = 200.0

/** The wide line grows past [DAMAGE_LINE_MAX] for bigger hits, up to this. */
private const val WIDE_LINE_MAX = 300.0

/** Where the wide line's last tick is for [marks]: 200%, or the next 25% over the hardest hit, never past 300%. */
internal fun wideLineEnd(marks: List<LineMark>): Double =
    (ceil((marks.maxOfOrNull { it.percent } ?: 0.0) / 25.0) * 25.0).coerceIn(DAMAGE_LINE_MAX, WIDE_LINE_MAX)

/** How far apart the wide line's rows of sprites stand, in dp: 40, or less when [rows] of them would not fit in [room]. */
internal fun laneStep(rows: Int, room: Float, sprite: Float = 32f): Float = if (rows <= 1) 40f else minOf(40f, ((room - sprite) / (rows - 1)).coerceAtLeast(8f))

private val SQUARE = 8.dp
private val SMALL_TICKS = listOf(50.0, 100.0, 150.0)

/**
 * The small damage line (C14): one 8dp square in the type's colour per mark at its average damage, dashed lines at 50, 100 and 150%.
 * Squares that would touch stand on top of each other. It is read as [spoken]; the wide line has the sprites to tap.
 */
@Composable
fun DamageLineStrip(marks: List<LineMark>, spoken: String, modifier: Modifier = Modifier) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val dash = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val edge = MaterialTheme.colorScheme.outline
    val types = LocalPokiTypeColors.current
    val style = MaterialTheme.pokiType.caption
    val measurer = rememberTextMeasurer()
    val labels = remember(measurer, style) { SMALL_TICKS.map { measurer.measure("${it.toInt()}%", style, maxLines = 1) } }
    val labelHeight = with(LocalDensity.current) { labels.first().size.height.toDp() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.fillMaxWidth().height(labelHeight + 34.dp).semantics { contentDescription = spoken; role = Role.Image }) {
        val px = PixelLines.outline.toPx().roundToInt().coerceAtLeast(1).toFloat()
        val square = SQUARE.toPx().roundToInt().toFloat()
        // 200% leaves the square and its outline inside the line.
        val run = size.width - 10.dp.toPx()
        fun at(percent: Double) = (percent.coerceIn(0.0, DAMAGE_LINE_MAX) / DAMAGE_LINE_MAX * run).toFloat().roundToInt().toFloat().let { if (rtl) size.width - it else it }
        val axis = size.height - labels.first().size.height - 2.dp.toPx().roundToInt()
        SMALL_TICKS.forEachIndexed { i, tick ->
            dashedLine(dash, at(tick), axis - 25.dp.toPx(), axis + px, px)
            drawText(labels[i], color = soft, topLeft = Offset(at(tick) - labels[i].size.width / 2f, size.height - labels[i].size.height))
        }
        drawRect(ink, Offset(0f, axis), Size(size.width, px))
        val hit = marks.filter { it.percent.isFinite() && it.percent > 0.0 }
        val xs = hit.map { at(it.percent).toDouble().let { x -> if (rtl) x - square else x } }
        stackLanes(xs, lanes = 3, gap = (square + 2 * px).toDouble()).forEachIndexed { i, lane ->
            val top = axis - px - square - lane * 10.dp.toPx().roundToInt()
            drawRect(edge, Offset(xs[i].toFloat() - px, top - px), Size(square + 2 * px, square + 2 * px))
            drawRect(types[hit[i].type].chip, Offset(xs[i].toFloat(), top), Size(square, square))
        }
    }
}

/** A dashed line down from [top] to [bottom]: 3dp drawn, 3dp left out, on whole pixels. */
private fun DrawScope.dashedLine(colour: Color, x: Float, top: Float, bottom: Float, width: Float) {
    val d = 3.dp.toPx().roundToInt().coerceAtLeast(1).toFloat()
    var y = top.roundToInt().toFloat()
    while (y < bottom) {
        drawRect(colour, Offset(x, y), Size(width, minOf(d, bottom - y)))
        y += 2 * d
    }
}

/** What the wide line keeps left of 0% and right of its last tick, in dp. */
private const val WIDE_START = 16f
private const val WIDE_END = 44f

/** One percent on the wide line: at most 3dp, at least the whole line in view. */
const val WIDE_UNIT_MAX = 3f
fun wideUnitMin(width: Float, end: Double): Float = ((width - 2 * WIDE_START - 40f) / end.toFloat()).coerceIn(0.5f, WIDE_UNIT_MAX)

/** The wide line opens with the weakest hit this many dp in. */
const val WIDE_LEAD = 52f

/** How far one tap on − or + zooms. */
const val WIDE_ZOOM = 1.25f

/**
 * The wide damage line (C14b): every mark's sprite at its average damage, with a dashed line each 25%, "2 hits" over 50% and "1 hit" over
 * 100%. Only this part moves sideways. [unit]: dp per percent, asked to change through [onZoom] by two fingers. A tap on a sprite is
 * [onTap]; [chosen] has the ink edge. Sprites with nearly the same number stand on top of each other.
 */
@Composable
fun DamageLineWide(
    marks: List<LineMark>, unit: Float, onZoom: (Float) -> Unit, chosen: String?, onTap: (LineMark) -> Unit, modifier: Modifier = Modifier, scroll: ScrollState = rememberScrollState(),
) {
    val hit = remember(marks) { marks.filter { it.percent.isFinite() && it.percent > 0.0 } }
    val end = wideLineEnd(hit)
    val width = WIDE_START + end.toFloat() * unit + WIDE_END
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val faint = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    // Few ticks when the line is small, so their numbers never touch.
    val tickStep = if (25f * unit >= 36f * LocalDensity.current.fontScale) 25 else 50
    val ticks = (tickStep..end.toInt() step tickStep).toList()
    val labels = remember(measurer, t, ticks) { ticks.map { measurer.measure("$it%", t.caption, maxLines = 1) } }
    val heads = remember(measurer, t) { listOf(50.0 to "2 hits", 100.0 to "1 hit").map { (p, w) -> p to measurer.measure(w, t.label, maxLines = 1) } }
    val zoom by rememberUpdatedState(onZoom)
    val pinch = rememberTransformableState { z, _, _ -> zoom(z) }
    BoxWithConstraints(modifier.fillMaxWidth().clipToBounds().transformable(pinch, canPan = { false }, lockRotationOnZoomPan = true)) {
        val density = LocalDensity.current
        val view = maxWidth.value
        val bottom = with(density) { labels.first().size.height.toDp().value } + 10f
        val top = with(density) { heads.first().second.size.height.toDp().value } + 5f
        val lanes = remember(hit, unit) { stackLanes(hit.map { it.percent.coerceAtMost(end) * unit }, lanes = 8, gap = 40.0) }
        val step = laneStep((lanes.maxOrNull() ?: 0) + 1, maxHeight.value - bottom - 8f - top)
        // The middle of the view stays in the middle when the zoom changes.
        var drawn by remember { mutableFloatStateOf(unit) }
        LaunchedEffect(unit) {
            if (drawn == unit) return@LaunchedEffect
            val middle = (scroll.value / density.density + view / 2 - WIDE_START) / drawn
            drawn = unit
            withFrameNanos {}
            scroll.scrollTo(((middle * unit + WIDE_START - view / 2) * density.density).roundToInt())
        }
        // It opens with the weakest hit [WIDE_LEAD] in.
        var placed by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(hit.isNotEmpty()) {
            if (placed || hit.isEmpty()) return@LaunchedEffect
            placed = true
            scroll.scrollTo((((hit.minOf { it.percent }.toFloat() * unit + WIDE_START - 16f - WIDE_LEAD)) * density.density).roundToInt())
        }
        Box(Modifier.fillMaxHeight().horizontalScroll(scroll)) {
            Box(Modifier.width(maxOf(width, view).dp).fillMaxHeight()) {
                Canvas(Modifier.matchParentSize().clearAndSetSemantics {}) {
                    val px = PixelLines.outline.toPx().roundToInt().coerceAtLeast(1).toFloat()
                    fun x(percent: Double) = ((WIDE_START + percent.toFloat() * unit).dp.toPx()).roundToInt().toFloat()
                    val axis = size.height - bottom.dp.toPx().roundToInt()
                    ticks.forEachIndexed { i, tick ->
                        dashedLine(if (tick == 50 || tick == 100) soft else faint, x(tick.toDouble()), top.dp.toPx(), axis, px)
                        drawText(labels[i], color = soft, topLeft = Offset(x(tick.toDouble()) - labels[i].size.width / 2f, size.height - 4.dp.toPx() - labels[i].size.height))
                    }
                    heads.forEach { (p, l) -> drawText(l, color = ink, topLeft = Offset(x(p) - l.size.width / 2f, 0f)) }
                    drawRect(ink, Offset(0f, axis - px), Size(size.width, px))
                }
                hit.forEachIndexed { i, m ->
                    Box(
                        Modifier.align(Alignment.BottomStart).offset(x = (WIDE_START + m.percent.coerceAtMost(end).toFloat() * unit - 24f).dp, y = -(bottom + lanes[i] * step).dp)
                            .size(48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show its row") { onTap(m) }
                            .semantics { contentDescription = "${m.name}, ${m.percent.roundToInt()}% on average"; selected = m.key == chosen },
                        contentAlignment = Alignment.Center,
                    ) {
                        SpriteSlot(m.spriteId, m.type, 32.dp, contentDescription = null)
                        if (m.key == chosen) Box(Modifier.size(36.dp).pixelSurface(PixelShapes.c2, Color.Transparent, MaterialTheme.selection.fill))
                    }
                }
            }
        }
    }
}
