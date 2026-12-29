package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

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

/** The ruler family's sizes, so the Speed line reads as the same kind of chart: the gap between stacked sprites, the line's height, a tick's drop. */
internal object RulerLook {
    val laneStep = 2.dp
    val track = 6.dp
    val tickDrop = 3.dp
}
