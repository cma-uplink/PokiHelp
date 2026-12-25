package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/**
 * One sprite on the wide line: [index] into the values given, its [column] (left to right), its [stack] (0 next to the line, higher
 * further away) and whether it sits [above] the line.
 */
@Immutable
data class WideSpot(val index: Int, val column: Int, val stack: Int, val above: Boolean)

/**
 * Where everything sits on the expanded line, in dp from its left end. [columnValues]: each distinct value, left to right;
 * [columnX]: each column's centre; [width]: the whole line. [aboveStacks] and [belowStacks]: how many sprites stack on each side at
 * most. [lane]: one sprite's lane. [reversed]: the lower value is on the right (Trick Room).
 */
@Immutable
class WideLayout(
    val spots: List<WideSpot>, val columnValues: List<Double>, val columnX: List<Float>, val width: Float, val lane: Float, val reversed: Boolean,
) {
    private val byIndex = spots.associateBy { it.index }
    val aboveStacks: Int = spots.filter { it.above }.maxOfOrNull { it.stack + 1 } ?: 0
    val belowStacks: Int = spots.filterNot { it.above }.maxOfOrNull { it.stack + 1 } ?: 0

    /** The centre of the sprite for value [index]. */
    fun x(index: Int): Float = columnX[byIndex.getValue(index).column]

    /** Where [value] would sit: between the two columns around it, in proportion; past an end, one dp per unit of the nearest gap. */
    fun xOf(value: Double): Float {
        if (columnX.isEmpty()) return lane / 2
        val k = if (reversed) -value else value
        val keys = columnValues.map { if (reversed) -it else it }
        if (k <= keys.first()) return columnX.first()
        if (k >= keys.last()) return columnX.last()
        val i = keys.indexOfLast { it <= k }
        val f = (k - keys[i]) / (keys[i + 1] - keys[i])
        return columnX[i] + (columnX[i + 1] - columnX[i]) * f.toFloat()
    }

    /** The leftmost and rightmost centres of the sprites for [indices]; null when none is on the line. */
    fun span(indices: List<Int>): Pair<Float, Float>? {
        val xs = indices.mapNotNull { byIndex[it]?.let { s -> columnX[s.column] } }
        return if (xs.isEmpty()) null else xs.min() to xs.max()
    }

    /** The column whose centre is nearest [x]: what zoom keeps in the middle. */
    fun nearestColumn(x: Float): Int = columnX.indices.minByOrNull { abs(columnX[it] - x) } ?: 0
}

/**
 * Lays [values] out on a line where no two sprites overlap: each distinct value is a column (the lower left, or right when
 * [reversed]), at least one [lane] after the last and further when the values are further apart than that at [unit] dp per unit of
 * value, so wide gaps keep their proportion. Equal values share a column and stack, each side on its own ([above] says whose), in
 * list order. Every sprite fits on the line: the first centre is half a lane in, and the line ends half a lane after the last.
 */
fun wideLineLayout(values: List<Double>, above: List<Boolean>, reversed: Boolean, lane: Float, unit: Float): WideLayout {
    val distinct = values.distinct().sortedBy { if (reversed) -it else it }
    val xs = ArrayList<Float>(distinct.size)
    distinct.forEachIndexed { i, v ->
        xs += if (i == 0) lane / 2 else xs[i - 1] + maxOf(lane, (abs(v - distinct[i - 1]) * unit).toFloat())
    }
    val column = distinct.withIndex().associate { (i, v) -> v to i }
    val stacks = HashMap<Pair<Int, Boolean>, Int>()
    val spots = values.indices.map { i ->
        val c = column.getValue(values[i])
        val key = c to above[i]
        val stack = stacks[key] ?: 0
        stacks[key] = stack + 1
        WideSpot(i, c, stack, above[i])
    }
    val width = if (xs.isEmpty()) lane else xs.last() + lane / 2
    return WideLayout(spots, distinct, xs, width, lane, reversed)
}

/**
 * Where the expanded line opens, in dp of scroll: your own Pokémon (their centres span [focusLo]..[focusHi]) centred when they fit
 * in the [viewport]; else the right end of them, the one that moves first, at the viewport's right edge. Clamped to the line.
 */
fun wideStartScroll(focusLo: Float, focusHi: Float, lane: Float, width: Float, viewport: Float): Float {
    val max = (width - viewport).coerceAtLeast(0f)
    val fits = focusHi - focusLo + lane <= viewport
    val target = if (fits) (focusLo + focusHi) / 2 - viewport / 2 else focusHi + lane / 2 - viewport
    return target.coerceIn(0f, max)
}

/** The scroll that brings the sprite centred at [x] into view, centred; null when it is in view already at [scroll]. */
fun wideRevealScroll(x: Float, lane: Float, scroll: Float, viewport: Float, width: Float): Float? {
    if (x - lane / 2 >= scroll && x + lane / 2 <= scroll + viewport) return null
    return (x - viewport / 2).coerceIn(0f, (width - viewport).coerceAtLeast(0f))
}
