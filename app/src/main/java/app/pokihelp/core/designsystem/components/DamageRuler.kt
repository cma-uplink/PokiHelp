package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.floor
import kotlin.math.roundToInt

/** Where the line ends: 100% is the KO mark, and the last third (100–150%) is the KO zone. Anything higher sits at the end. */
const val RULER_MAX_PCT = 150.0

/** How many rows of sprites may stack over one spot before they overlap. */
const val RULER_LANES = 4

/**
 * One placed value: [index] into the values given, [fraction] of the line (0..1), [lane] (0 = on the line, higher stacks up) and
 * whether it reaches the KO zone ([ko]: 100% or more).
 */
@Immutable
data class RulerSpot(val index: Int, val fraction: Double, val lane: Int, val ko: Boolean)

/**
 * Places [values] (damage %, one per threat, in list order) on a 0..[maxPct] line. A value above [maxPct] sits at the end of the KO
 * zone; zero, negative, NaN or infinite values (no damage, immune) get no spot, so the line never places a NaN. Values closer than
 * [gap] points stack: each goes to the lowest of [lanes] lanes whose last spot is at least [gap] behind it, lowest value first and,
 * on a tie, the earlier index (the more used threat) lower. When every lane is taken it joins the lane whose last spot is furthest
 * back, so it overlaps as little as it can.
 */
fun rulerSlots(values: List<Double>, maxPct: Double = RULER_MAX_PCT, lanes: Int, gap: Double = 0.0): List<RulerSpot> {
    if (lanes <= 0 || maxPct <= 0.0) return emptyList()
    val placed = values.withIndex()
        .filter { (_, v) -> v.isFinite() && v > 0.0 }
        .map { (i, v) -> Triple(i, v.coerceAtMost(maxPct), v >= 100.0) }
        .sortedWith(compareBy({ it.second }, { it.first }))
    val laneOf = stackLanes(placed.map { it.second }, lanes, gap)
    return placed.mapIndexed { k, (i, v, ko) -> RulerSpot(i, v / maxPct, laneOf[k], ko) }
}

/**
 * The lane of each of [values] (one per value, in the order given) on a line where values closer than [gap] would overlap: lowest
 * value first and, on a tie, the earlier one lower, each goes to the lowest of [lanes] lanes whose last value is at least [gap]
 * behind it. A tie always stacks. When every lane is taken it joins the lane whose last value is furthest back. Shared by the damage
 * ruler and the Speed line. No lanes: an empty list.
 */
fun stackLanes(values: List<Double>, lanes: Int, gap: Double = 0.0): List<Int> {
    if (lanes <= 0) return emptyList()
    val laneEnd = DoubleArray(lanes) { Double.NEGATIVE_INFINITY }
    val out = IntArray(values.size)
    values.indices.sortedWith(compareBy({ values[it] }, { it })).forEach { k ->
        val v = values[k]
        // A tie always stacks, even with no gap asked for.
        val free = (0 until lanes).firstOrNull { l -> laneEnd[l] == Double.NEGATIVE_INFINITY || (v - laneEnd[l] >= gap && v != laneEnd[l]) }
        val lane = free ?: (0 until lanes).minBy { laneEnd[it] }
        laneEnd[lane] = v
        out[k] = lane
    }
    return out.toList()
}

/** The summary's three counts: KO in one hit, in two, and three or more (no KO within the calc's hits counts here too). */
@Immutable
data class RulerCounts(val ko: Int, val twoHits: Int, val more: Int)

/** Counts [koHits], one per threat that takes damage: 1 is a KO, 2 two hits, anything else (3+, or null for no KO) "3+ hits". */
fun rulerCounts(koHits: List<Int?>): RulerCounts =
    RulerCounts(koHits.count { it == 1 }, koHits.count { it == 2 }, koHits.count { it == null || it >= 3 })

/** "KO 3 · 2 hits 9 · 3+ hits 8". */
fun rulerSummaryLine(c: RulerCounts): String = "KO ${c.ko} · 2 hits ${c.twoHits} · 3+ hits ${c.more}"

/** The ruler's spoken summary: "Damage line, what you deal. KO in 1 hit: 3. 2 hits: 9. 3 or more hits: 8." */
fun rulerSpoken(side: String, c: RulerCounts): String =
    "Damage line, ${side.lowercase()}. KO in 1 hit: ${c.ko}. 2 hits: ${c.twoHits}. 3 or more hits: ${c.more}."

/** One threat on the ruler: its [key] (handed back on tap), name, sprite and type, its best hit's max % and the hits to KO (null: none). */
@Immutable
data class RulerMark(val key: String, val name: String, val spriteId: String?, val primaryType: String, val maxPercent: Double, val koHits: Int?)

/** The ruler family's sizes, so the Speed line reads as the same kind of chart: the gap between stacked sprites, the line's height, a tick's drop. */
internal object RulerLook {
    val laneStep = 2.dp
    val track = 6.dp
    val tickDrop = 3.dp
}

private val LANE_STEP = RulerLook.laneStep
private val TRACK_HEIGHT = RulerLook.track
private val TICK_DROP = RulerLook.tickDrop
private val DITHER = 2.dp
private val TICKS = listOf(0.0, 50.0, 100.0)

/**
 * The damage ruler: one pixel line from 0% to [maxPct], the KO zone past 100% dithered in the error tone, a dashed KO mark at 100%,
 * and each threat as a small sprite at its max %, stacked upward when they crowd ([rulerSlots]). Each value also leaves a 2 dp mark
 * on the line itself. Tapping a sprite calls [onMarkClick]. Under it, the one summary line ([rulerSummaryLine]). Threats that take
 * no damage are left off; when none does, one line: "No hits to show". TalkBack reads [rulerSpoken] for the whole line, then each
 * sprite as "<name>, up to N%". It adds no gold button: the screen's gold action stays its own. With [onExpand], a bare expand
 * button ends the summary line and a tap off the sprites opens the line big (the caller's [ExpandedLineSheet]).
 */
@Composable
fun DamageRuler(
    marks: List<RulerMark>,
    side: String,
    onMarkClick: (RulerMark) -> Unit,
    modifier: Modifier = Modifier,
    maxPct: Double = RULER_MAX_PCT,
    onExpand: (() -> Unit)? = null,
) {
    val hit = remember(marks) { marks.filter { it.maxPercent.isFinite() && it.maxPercent > 0.0 } }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    if (hit.isEmpty()) {
        Text("No hits to show", modifier, style = MaterialTheme.pokiType.body, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    val counts = remember(hit) { rulerCounts(hit.map { it.koHits }) }
    val spoken = rulerSpoken(side, counts)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val sprite = Sprites.inline
            val spritePx = with(density) { sprite.toPx() }
            val widthPx = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else with(density) { 320.dp.toPx() }
            val trackPx = (widthPx - spritePx).coerceAtLeast(1f)
            val gapPct = spritePx / trackPx * maxPct
            val spots = remember(hit, gapPct, maxPct) { rulerSlots(hit.map { it.maxPercent }, maxPct, RULER_LANES, gapPct) }
            val lanesUsed = (spots.maxOfOrNull { it.lane } ?: 0) + 1
            val labelStyle = MaterialTheme.pokiType.numberDense
            val measurer = rememberTextMeasurer()
            val labels = remember(measurer, labelStyle) { (TICKS.map { "${it.toInt()}%" } + "KO").map { measurer.measure(it, labelStyle, maxLines = 1) } }
            val labelH = labels.maxOf { it.size.height }
            val laneH = sprite + LANE_STEP
            val trackTop = laneH * lanesUsed
            val total = with(density) { trackTop + TRACK_HEIGHT + TICK_DROP + 2.dp + labelH.toDp() }
            // Along the line: 0% at the start edge, mirrored for RTL; the line runs between the first and last sprite centres.
            fun xAt(fraction: Double): Float = (spritePx / 2 + trackPx * fraction.toFloat()).let { if (rtl) widthPx - it else it }
            val outline = MaterialTheme.colorScheme.outline
            val trackFill = MaterialTheme.pokiColors.raisedFill
            val koFill = MaterialTheme.colorScheme.errorContainer
            val koInk = MaterialTheme.colorScheme.error
            val ink = MaterialTheme.colorScheme.onSurface
            Box(
                Modifier.fillMaxWidth().height(total)
                    .semantics { contentDescription = spoken }
                    .then(if (onExpand != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Expand the damage line", onClick = onExpand) else Modifier),
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val b = PixelLines.outline.toPx().roundToInt().coerceAtLeast(1).toFloat()
                    val top = trackTop.toPx().roundToInt().toFloat()
                    val h = TRACK_HEIGHT.toPx().roundToInt().toFloat()
                    val koAt = 100.0 / maxPct
                    val left = minOf(xAt(0.0), xAt(1.0))
                    val right = maxOf(xAt(0.0), xAt(1.0))
                    val koLeft = minOf(xAt(koAt), xAt(1.0))
                    val koRight = maxOf(xAt(koAt), xAt(1.0))
                    // The line: outline, then the plain fill, then the KO zone in its tone with a 2 dp checker of the error ink.
                    drawRect(outline, Offset(left - b, top - b), Size(right - left + 2 * b, h + 2 * b))
                    drawRect(trackFill, Offset(left, top), Size(right - left, h))
                    drawRect(koFill, Offset(koLeft, top), Size(koRight - koLeft, h))
                    val d = DITHER.toPx().roundToInt().coerceAtLeast(1).toFloat()
                    var col = 0
                    var x = koLeft
                    while (x < koRight) {
                        var row = 0
                        var y = top
                        while (y < top + h) {
                            if ((col + row) % 2 == 0) drawRect(koInk.copy(alpha = 0.45f), Offset(x, y), Size(minOf(d, koRight - x), minOf(d, top + h - y)))
                            y += d; row++
                        }
                        x += d; col++
                    }
                    // The KO mark at 100%: a dashed pixel line up through the sprite lanes.
                    val koX = xAt(koAt).roundToInt().toFloat()
                    var dy = 0f
                    while (dy < top) {
                        drawRect(koInk.copy(alpha = 0.6f), Offset(koX - b, dy), Size(2 * b, minOf(d * 2, top - dy)))
                        dy += d * 4
                    }
                    // Ticks and their labels under the line, one face; "KO" centred on the zone in the error ink.
                    val labelTop = top + h + b + TICK_DROP.toPx() + 2.dp.toPx()
                    TICKS.forEachIndexed { i, pct ->
                        val tx = xAt(pct / maxPct).roundToInt().toFloat()
                        drawRect(outline, Offset(tx - b / 2, top + h), Size(b, b + TICK_DROP.toPx()))
                        val l = labels[i]
                        val lx = (tx - l.size.width / 2f).coerceIn(0f, (size.width - l.size.width).coerceAtLeast(0f))
                        drawText(l, color = dim, topLeft = Offset(lx, labelTop))
                    }
                    val ko = labels.last()
                    val kx = ((koLeft + koRight) / 2f - ko.size.width / 2f).coerceIn(0f, (size.width - ko.size.width).coerceAtLeast(0f))
                    // Only when it clears the 100% label; else the dithered zone says it alone.
                    val hundred = labels[2]
                    val hundredRight = xAt(koAt) + hundred.size.width / 2f
                    val hundredLeft = xAt(koAt) - hundred.size.width / 2f
                    if (kx >= hundredRight + b || kx + ko.size.width <= hundredLeft - b) drawText(ko, color = koInk, topLeft = Offset(kx, labelTop))
                    // Each value's own mark on the line, 2 dp wide in the ink.
                    spots.forEach { s ->
                        val sx = xAt(s.fraction).roundToInt().toFloat()
                        drawRect(ink, Offset(sx - b, top), Size(2 * b, h))
                    }
                }
                // Draw order: list order, so a crowded lane's later threat sits on top; lane 0 rests on the line.
                spots.sortedBy { it.index }.forEach { s ->
                    val m = hit[s.index]
                    val cx = xAt(s.fraction)
                    val y = with(density) { (trackTop - laneH * (s.lane + 1)).roundToPx() }
                    Box(
                        Modifier.absoluteOffset { IntOffset((cx - spritePx / 2).roundToInt(), y) }.size(sprite)
                            .pixelClickable(role = Role.Button, onClickLabel = "Show its row") { onMarkClick(m) }
                            .semantics { contentDescription = "${m.name}, up to ${halfUp(m.maxPercent)}%" },
                    ) {
                        SpriteSlot(m.spriteId, m.primaryType, sprite, contentDescription = null)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                rulerSummaryLine(counts), Modifier.weight(1f).clearAndSetSemantics {}, style = MaterialTheme.pokiType.body, color = Color.Unspecified,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize, maxFontSize = MaterialTheme.pokiType.body.fontSize, stepSize = 0.5.sp),
            )
            if (onExpand != null) ExpandLineButton("Expand the damage line", onExpand)
        }
    }
}

private fun halfUp(p: Double): Long = floor(p + 0.5).toLong()
