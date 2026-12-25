package app.pokihelp.feature.teams.page

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ExpandLineButton
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.RULER_LANES
import app.pokihelp.core.designsystem.components.RulerLook
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.stackLanes
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** One placed row: [index] into the rows given, [fraction] of the line (0 = left, 1 = right, the side that moves first), its [lane] (0 next to the line) and side. */
@Immutable
data class SpeedSpot(val index: Int, val fraction: Double, val lane: Int, val mine: Boolean)

/**
 * Where [speed] sits on a line from [lo] to [hi]: the one that moves first is on the right, so faster is right and, under
 * [trickRoom], slower is right. One Speed only ([lo] == [hi]) sits in the middle, never a NaN.
 */
fun speedFraction(speed: Int, lo: Int, hi: Int, trickRoom: Boolean): Double {
    if (hi <= lo) return 0.5
    val f = ((speed - lo).toDouble() / (hi - lo)).coerceIn(0.0, 1.0)
    return if (trickRoom) 1.0 - f else f
}

/** Lanes for your side: one per member, so your six never overlap. */
const val SPEED_LINE_MY_LANES = 6

/**
 * Places [speeds] (one per row; [mine] says whose) on one line from the slowest to the fastest ([speedFraction]). Each side stacks
 * on its own ([stackLanes]): yours up from the line in [myLanes], foes down from it in [lanes]; within [gap] of the line (a
 * fraction) they stack, a tie always. One spot per row, in row order. No lanes: none.
 */
fun speedLineSlots(speeds: List<Int>, mine: List<Boolean>, trickRoom: Boolean, lanes: Int, gap: Double = 0.0, myLanes: Int = lanes): List<SpeedSpot> {
    if (lanes <= 0 || myLanes <= 0 || speeds.isEmpty()) return emptyList()
    val lo = speeds.min()
    val hi = speeds.max()
    val at = speeds.map { speedFraction(it, lo, hi, trickRoom) }
    val lane = IntArray(speeds.size)
    for (side in listOf(true, false)) {
        val idx = speeds.indices.filter { mine[it] == side }
        stackLanes(idx.map { at[it] }, if (side) myLanes else lanes, gap).forEachIndexed { k, l -> lane[idx[k]] = l }
    }
    return speeds.indices.map { SpeedSpot(it, at[it], lane[it], mine[it]) }
}

private val TICK_STEPS = listOf(1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500, 1000)

/**
 * The axis numbers between [lo] and [hi]: the multiples of the smallest round step (5, 10, 25, 50...) that gives at most [maxTicks].
 * One Speed only: that number. [maxTicks] under 1: none.
 */
fun speedTicks(lo: Int, hi: Int, maxTicks: Int): List<Int> {
    if (maxTicks < 1) return emptyList()
    if (hi <= lo) return listOf(lo)
    fun ticks(step: Int): List<Int> {
        val first = ceil(lo.toDouble() / step).toInt()
        val last = floor(hi.toDouble() / step).toInt()
        return if (last < first) emptyList() else (first..last).map { it * step }
    }
    val step = TICK_STEPS.firstOrNull { ticks(it).size <= maxTicks } ?: return emptyList()
    return ticks(step)
}

/** Yours that move first against each foe, by Speed (as the cards' "Moves before"), and how many such pairs there are. */
private fun firstPairs(rows: List<SpeedRow>, trickRoom: Boolean): Pair<Int, Int> {
    val mine = rows.filter { it.line.slot != null }
    val foes = rows.filter { it.line.slot == null }
    return mine.sumOf { m -> foes.count { f -> orderOf(m.speed, f.speed, trickRoom) == Order.FIRST } } to mine.size * foes.size
}

/**
 * "You move first in 14 of 36 pairs · First: Garchomp (foe)" (each of yours against each foe, by Speed); with no foes "First:
 * Garchomp · Yours 6". The count leads, so a narrow screen's ellipsis cuts the name, which the first row shows anyway.
 */
fun speedLineSummary(rows: List<SpeedRow>, trickRoom: Boolean): String {
    val top = rows.firstOrNull() ?: return ""
    val tags = listOfNotNull("foe".takeIf { top.line.slot == null }, "tie".takeIf { top.tiedWith.isNotEmpty() })
    val first = "First: ${displayName(top.line.species)}" + if (tags.isEmpty()) "" else " (${tags.joinToString(", ")})"
    val anyFoe = rows.any { it.line.slot == null }
    if (!anyFoe) return "$first · Yours ${rows.size}"
    val (wins, pairs) = firstPairs(rows, trickRoom)
    return "You move first in $wins of $pairs pairs · $first"
}

/** What TalkBack reads for the line: "Speed line, moves first to last: Garchomp 169, Sneasler 152 (foe), …. You move first in 2 of 6 pairs." */
fun speedLineSpoken(rows: List<SpeedRow>, trickRoom: Boolean): String {
    val order = rows.joinToString(", ") { "${displayName(it.line.species)} ${it.speed}" + if (it.line.slot == null) " (foe)" else "" }
    val pairs = if (rows.any { it.line.slot == null }) firstPairs(rows, trickRoom).let { (w, n) -> " You move first in $w of $n pairs." } else ""
    return "Speed line, ${if (trickRoom) "Trick Room, " else ""}moves first to last: $order.$pairs"
}

/**
 * The Speed line: the damage ruler's look on one axis of real Speed, the side that moves first always on the right (Trick Room flips
 * it). Yours stack above the line, foes below the axis numbers; each leaves a 2 dp mark on the line. Tapping one of yours opens it
 * ([onEdit]); foes are not buttons. Under it the one summary line ([speedLineSummary]). TalkBack reads the whole order once
 * ([speedLineSpoken]); the rows below stay the full-size way in. With [expand], an expand button in the header, and a tap anywhere
 * else on the chart, opens it big ([SpeedLineSheet]): every sprite in its own lane, each one explained on a tap.
 */
@Composable
internal fun SpeedLineChart(
    rows: List<SpeedRow>, trickRoom: Boolean, onEdit: (slot: Int) -> Unit, modifier: Modifier = Modifier,
    summaryText: String? = null, // the Board's own line (priority can put a slower one first); null: [speedLineSummary]
    expand: SpeedLineMore? = null, // the Speed tab's: the chart opens big; the Board's four never crowd
) {
    if (rows.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    if (open && expand != null) SpeedLineSheet(rows, trickRoom, expand, onEdit) { open = false }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val caption = MaterialTheme.pokiType.caption
    val anyFoe = rows.any { it.line.slot == null }
    val spoken = remember(rows, trickRoom) { speedLineSpoken(rows, trickRoom) }
    val bySpeed = remember(rows, trickRoom) { speedLineSummary(rows, trickRoom) }
    val summary = summaryText ?: bySpeed
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // One face: the sides on the left, the direction at the right end; then the expand button, outside the cleared words.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                if (anyFoe) Text("Yours above, foes below", Modifier.weight(1f), style = caption, color = dim, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                else Spacer(Modifier.weight(1f))
                Text("Moves first", style = caption, color = dim, maxLines = 1, softWrap = false)
                PixelIcon(PixelIcons.chevronRight, null, tint = dim)
            }
            if (expand != null) ExpandLineButton("Expand the Speed line", { open = true })
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val sprite = Sprites.inline
            val spritePx = with(density) { sprite.toPx() }
            val widthPx = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else with(density) { 320.dp.toPx() }
            val trackPx = (widthPx - spritePx).coerceAtLeast(1f)
            val gap = (spritePx / trackPx).toDouble()
            val spots = remember(rows, trickRoom, gap) { speedLineSlots(rows.map { it.speed }, rows.map { it.line.slot != null }, trickRoom, RULER_LANES, gap, SPEED_LINE_MY_LANES) }
            val lo = rows.minOf { it.speed }
            val hi = rows.maxOf { it.speed }
            val labelStyle = MaterialTheme.pokiType.numberDense
            val measurer = rememberTextMeasurer()
            val wide = remember(measurer, labelStyle) { measurer.measure("888", labelStyle, maxLines = 1).size }
            // Room for a label and a label's width of air each: at least one number.
            val maxTicks = ((trackPx + wide.width) / (wide.width * 2f)).toInt().coerceAtLeast(1)
            val ticks = remember(lo, hi, maxTicks) { speedTicks(lo, hi, maxTicks) }
            val labels = remember(ticks, measurer, labelStyle) { ticks.map { measurer.measure(it.toString(), labelStyle, maxLines = 1) } }
            val mineLanes = spots.filter { it.mine }.maxOfOrNull { it.lane + 1 } ?: 0
            val foeLanes = spots.filterNot { it.mine }.maxOfOrNull { it.lane + 1 } ?: 0
            val laneH = sprite + RulerLook.laneStep
            val trackTop = laneH * mineLanes
            val labelTop = trackTop + RulerLook.track + RulerLook.tickDrop + 2.dp
            val foeTop = labelTop + with(density) { wide.height.toDp() } + RulerLook.laneStep
            val total = if (foeLanes > 0) foeTop + laneH * foeLanes else foeTop
            // Left to right whatever the layout direction: the side that moves first is the right end.
            fun xAt(fraction: Double): Float = spritePx / 2 + trackPx * fraction.toFloat()
            val outline = MaterialTheme.colorScheme.outline
            val trackFill = MaterialTheme.pokiColors.raisedFill
            val ink = MaterialTheme.colorScheme.onSurface
            val shiny = LocalSlotShiny.current
            Box(
                Modifier.fillMaxWidth().height(total)
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        if (expand != null) { role = Role.Button; onClick("Expand the Speed line") { open = true; true } }
                    }
                    // A tap off your own sprites (a foe, the line, the gaps) opens it big.
                    .then(if (expand != null) Modifier.pixelClickable { open = true } else Modifier),
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val b = PixelLines.outline.toPx().roundToInt().coerceAtLeast(1).toFloat()
                    val top = trackTop.toPx().roundToInt().toFloat()
                    val h = RulerLook.track.toPx().roundToInt().toFloat()
                    val left = xAt(0.0)
                    val right = xAt(1.0)
                    drawRect(outline, Offset(left - b, top - b), Size(right - left + 2 * b, h + 2 * b))
                    drawRect(trackFill, Offset(left, top), Size(right - left, h))
                    // Ticks always; a number only where it clears the last one drawn.
                    val labelY = labelTop.toPx()
                    var lastRight = Float.NEGATIVE_INFINITY
                    ticks.indices.sortedBy { xAt(speedFraction(ticks[it], lo, hi, trickRoom)) }.forEach { i ->
                        val tx = xAt(speedFraction(ticks[i], lo, hi, trickRoom)).roundToInt().toFloat()
                        drawRect(outline, Offset(tx - b / 2, top + h), Size(b, b + RulerLook.tickDrop.toPx()))
                        val l = labels[i]
                        val lx = (tx - l.size.width / 2f).coerceIn(0f, (size.width - l.size.width).coerceAtLeast(0f))
                        if (lx >= lastRight + 2 * b) {
                            drawText(l, color = dim, topLeft = Offset(lx, labelY))
                            lastRight = lx + l.size.width
                        }
                    }
                    spots.forEach { s ->
                        val sx = xAt(s.fraction).roundToInt().toFloat()
                        drawRect(ink, Offset(sx - b, top), Size(2 * b, h))
                    }
                }
                // The first to move drawn last, so it stays on top where full lanes overlap.
                spots.sortedByDescending { it.index }.forEach { s ->
                    val r = rows[s.index]
                    val slot = r.line.slot
                    val species = r.line.species
                    val cx = xAt(s.fraction)
                    val y = with(density) { if (s.mine) (trackTop - laneH * (s.lane + 1)).roundToPx() else (foeTop + laneH * s.lane).roundToPx() }
                    Box(
                        Modifier.absoluteOffset { IntOffset((cx - spritePx / 2).roundToInt(), y) }.size(sprite)
                            .then(if (slot != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Edit ${displayName(species)}") { onEdit(slot) } else Modifier),
                    ) {
                        SpriteSlot(species.spriteId, species.types.first(), sprite, shiny = shiny(slot), contentDescription = null)
                    }
                }
            }
        }
        Text(
            summary, Modifier.fillMaxWidth().clearAndSetSemantics {}, style = MaterialTheme.pokiType.body, color = Color.Unspecified,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize, maxFontSize = MaterialTheme.pokiType.body.fontSize, stepSize = 0.5.sp),
        )
    }
}
