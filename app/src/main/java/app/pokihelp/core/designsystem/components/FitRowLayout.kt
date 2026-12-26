package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Between the name line, the symbols under it and the note (the text column's spacedBy). */
private val LINE_GAP = 2.dp

private const val SPRITE = 0
private const val NUMBER = 1
private const val NAMES = 2
private const val NAME_SPOKEN = 3
private const val SYMBOLS = 4
private const val NOTE = 5
private const val ICON = 6
private const val VALUE = 7
private const val LABEL = 8

/**
 * [PokemonListRow]'s row (not the Dex number-column one) as one layout. It used to sit in a BoxWithConstraints, a
 * subcomposition per row, because the width picks the name style, where the symbols go and whether the value's label goes
 * under it. Here those choices ([fit]) are made in measure, and the children are measured and placed by the rules of the
 * Row, Column and spacedBy gaps they replace (sprite, then the value, then the weighted text column; centred on the cross
 * axis; the value and its label on one baseline), so the row looks the same.
 *
 * [names] holds the name in every [rowStyles] size, biggest first; only the chosen one is measured and drawn. [nameSpoken]
 * carries the name's words for TalkBack, so it is heard once whichever size shows.
 */
@Composable
internal fun FitRowLayout(
    fit: RowFitCache,
    sprite: @Composable () -> Unit, number: @Composable () -> Unit, names: @Composable () -> Unit, nameSpoken: @Composable () -> Unit,
    symbols: @Composable () -> Unit, note: @Composable () -> Unit,
    icon: @Composable () -> Unit, value: @Composable () -> Unit, label: @Composable () -> Unit,
) {
    val policy = remember(fit) { fitRowPolicy(fit) }
    Layout(listOf(sprite, number, names, nameSpoken, symbols, note, icon, value, label), Modifier.fillMaxWidth(), policy)
}

/** A measured group of children: its size, and how to place them with its top-left at (x, y). */
private class Block(val width: Int, val height: Int, val place: Placeable.PlacementScope.(x: Int, y: Int) -> Unit)

private fun fitRowPolicy(fit: RowFitCache) = MultiContentMeasurePolicy { slots, constraints ->
    val rowPx = constraints.maxWidth
    val f = fit.at(rowPx)
    val maxH = constraints.maxHeight
    val rowGap = ROW_GAP.roundToPx()
    // The outer Row measures its unweighted children first, in order: the sprite, then the value; the column takes the rest.
    val outer = SpacedRun(rowPx, rowGap)
    val sprite = slots[SPRITE].single().measure(Constraints(0, outer.room, 0, maxH)).also { outer.add(it.width) }
    val trailing = if (slots[VALUE].isEmpty()) null else {
        trailingBlock(slots, f.stacked, outer.room, maxH, TRAILING_GAP.roundToPx()).also { outer.add(it.width) }
    }
    val colW = ((if (rowPx != Constraints.Infinity) rowPx else constraints.minWidth) - outer.fixed).coerceAtLeast(0)
    val column = textColumn(slots, f, colW, maxH, NAME_GAP.roundToPx(), LINE_GAP.roundToPx())
    val width = maxOf(outer.fixed + colW.coerceIn(0, maxOf(0, rowPx - outer.fixed)), constraints.minWidth)
    val height = maxOf(sprite.height, column.height, trailing?.height ?: 0, constraints.minHeight)
    val xs = spacedPositions(listOfNotNull(sprite.width, column.width, trailing?.width), rowGap, width)
    layout(width, height) {
        sprite.placeRelative(xs[0], centred(sprite.height, height))
        column.place(this, xs[1], centred(column.height, height))
        trailing?.let { it.place(this, xs[2], centred(it.height, height)) }
    }
}

/** The text column: the name line, the symbols when they go under the name, then the note; [colW] wide, Start-aligned. */
private fun textColumn(slots: List<List<Measurable>>, f: RowFit, colW: Int, maxH: Int, nameGap: Int, lineGap: Int): Block {
    val lines = SpacedRun(maxH, lineGap)
    val line = nameLine(slots, f, colW, lines.room, nameGap).also { lines.add(it.height) }
    val below = if (f.symbolsBelow) slots[SYMBOLS].single().measure(Constraints(0, colW, 0, lines.room)).also { lines.add(it.height) } else null
    val notes = slots[NOTE].map { n -> n.measure(Constraints(0, colW, 0, lines.room)).also { lines.add(it.height) } }
    val height = lines.length.coerceAtLeast(0)
    val ys = spacedPositions(listOfNotNull(line.height, below?.height) + notes.map { it.height }, lineGap, height)
    return Block(colW, height) { x, y ->
        line.place(this, x, y + ys[0])
        below?.placeRelative(x, y + ys[1])
        notes.forEachIndexed { i, n -> n.placeRelative(x, y + ys[i + (if (below != null) 2 else 1)]) }
    }
}

/** Number, name (weighted, not filling) and the symbols beside it unless they went under; centred on one line. */
private fun nameLine(slots: List<List<Measurable>>, f: RowFit, colW: Int, maxH: Int, gap: Int): Block {
    val run = SpacedRun(colW, gap)
    val number = slots[NUMBER].single().measure(Constraints(0, run.room, 0, maxH)).also { run.add(it.width) }
    val symbols = if (f.symbolsBelow) null else slots[SYMBOLS].single().measure(Constraints(0, run.room, 0, maxH)).also { run.add(it.width) }
    val sizes = slots[NAMES]
    val name = sizes[f.style.coerceIn(sizes.indices)].measure(Constraints(0, (colW - run.fixed).coerceAtLeast(0), 0, maxH))
    val spoken = slots[NAME_SPOKEN].single().measure(Constraints.fixed(name.width, name.height)) // the name's own box: a 0×0 node can drop out of the accessibility tree
    val width = (run.fixed + name.width.coerceIn(0, maxOf(0, colW - run.fixed))).coerceAtLeast(0)
    val height = maxOf(number.height, name.height, symbols?.height ?: 0)
    val xs = spacedPositions(listOfNotNull(number.width, name.width, symbols?.width), gap, width)
    return Block(width, height) { x, y ->
        number.placeRelative(x + xs[0], y + centred(number.height, height))
        spoken.placeRelative(x + xs[1], y + centred(name.height, height))
        name.placeRelative(x + xs[1], y + centred(name.height, height))
        symbols?.let { it.placeRelative(x + xs[2], y + centred(it.height, height)) }
    }
}

/**
 * "600 BST" on one baseline (the glyph centred beside them), or, [stacked], the glyph and value centred on one line with the
 * label under them, both right-aligned. Stacked, the glyph stays beside the value, so a row with one is no taller than the others.
 */
private fun trailingBlock(slots: List<List<Measurable>>, stacked: Boolean, maxW: Int, maxH: Int, gap: Int): Block {
    val run = SpacedRun(maxW, gap)
    val icon = slots[ICON].firstOrNull()?.measure(Constraints(0, run.room, 0, maxH))?.also { run.add(it.width) }
    val value = slots[VALUE].single().measure(Constraints(0, run.room, 0, maxH)).also { run.add(it.width) }
    if (stacked) {
        val lineW = run.length.coerceAtLeast(0)
        val lineH = maxOf(icon?.height ?: 0, value.height)
        val lineXs = spacedPositions(listOfNotNull(icon?.width, value.width), gap, lineW)
        val label = slots[LABEL].firstOrNull()?.measure(Constraints(0, maxW, 0, if (maxH == Constraints.Infinity) maxH else (maxH - lineH).coerceAtLeast(0)))
        val width = maxOf(lineW, label?.width ?: 0)
        return Block(width, lineH + (label?.height ?: 0)) { x, y ->
            val lineX = x + width - lineW
            icon?.let { it.placeRelative(lineX + lineXs[0], y + centred(it.height, lineH)) }
            value.placeRelative(lineX + lineXs.last(), y + centred(value.height, lineH))
            label?.let { it.placeRelative(x + width - it.width, y + lineH) }
        }
    }
    val label = slots[LABEL].firstOrNull()?.measure(Constraints(0, run.room, 0, maxH))?.also { run.add(it.width) }
    val width = run.length.coerceAtLeast(0)
    val aligned = listOfNotNull(value, label)
    val before = aligned.maxOf { baseline(it) ?: 0 }
    val after = aligned.maxOf { it.height - (baseline(it) ?: it.height) }
    val height = maxOf(maxOf(icon?.height ?: 0, value.height, label?.height ?: 0), before + after)
    val xs = spacedPositions(listOfNotNull(icon?.width, value.width, label?.width), gap, width)
    val first = if (icon != null) 1 else 0
    return Block(width, height) { x, y ->
        icon?.let { it.placeRelative(x + xs[0], y + centred(it.height, height)) }
        value.placeRelative(x + xs[first], y + before - (baseline(value) ?: before))
        label?.let { it.placeRelative(x + xs[first + 1], y + before - (baseline(it) ?: before)) }
    }
}

private fun baseline(p: Placeable): Int? = p[FirstBaseline].takeIf { it != AlignmentLine.Unspecified }

/** Alignment.CenterVertically: half the free space, rounded. */
internal fun centred(size: Int, space: Int): Int = ((space - size) / 2f).roundToInt()

/**
 * Unweighted children of a Row or Column with spacedBy([gap]) along a [max]-long axis, measured in order as Row does: each
 * gets the [room] left, and the gap after it is cut short when the axis runs out.
 */
internal class SpacedRun(private val max: Int, private val gap: Int) {
    /** Children and the gaps after them so far. */
    var fixed = 0
        private set
    private var lastGap = 0

    val room: Int get() = if (max == Constraints.Infinity) Constraints.Infinity else (max - fixed).coerceAtLeast(0)

    fun add(size: Int) {
        val left = if (max == Constraints.Infinity) Constraints.Infinity else max - fixed
        lastGap = minOf(gap, (left - size).coerceAtLeast(0))
        fixed += size + lastGap
    }

    /** The run without the gap after its last child, when no weighted child follows. */
    val length: Int get() = fixed - lastGap
}

/** Arrangement.spacedBy([gap]): each child after the last plus the gap, never past [total] (the last ones are pulled back). */
internal fun spacedPositions(sizes: List<Int>, gap: Int, total: Int): IntArray {
    val out = IntArray(sizes.size)
    var occupied = 0
    sizes.forEachIndexed { i, size ->
        out[i] = minOf(occupied, total - size)
        occupied = out[i] + size + minOf(gap, total - out[i] - size)
    }
    return out
}
