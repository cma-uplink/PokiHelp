package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Spacing

/**
 * [count] chips from [chips] (one node each) on one line, as many as fit in order; when they do not all fit, a [MoreChip] "+N"
 * with a down chevron follows, spoken [moreSpoken] (the hidden count), and [onMore] runs on a tap (open the rest: wrapped rows,
 * a panel or a sheet). The team slot editor's Most used lines are the reference.
 */
@Composable
fun OneRowChips(count: Int, moreSpoken: (hidden: Int) -> String, onMore: () -> Unit, modifier: Modifier = Modifier, gap: Dp = Spacing.sm, chips: @Composable () -> Unit) =
    OneLineChips(count, gap, chips, modifier) { hidden -> MoreChip("+$hidden", false, moreSpoken(hidden), onClick = onMore) }

/**
 * [count] chips from [chips] (one node each) on one line, then, when they do not all fit, [arrow] for the hidden count. Measured
 * here, in one pass: [arrow] is composed once per possible count and only the one that is needed gets placed. A first chip too
 * wide for the line still shows (it wraps), so the line is never empty.
 */
@Composable
private fun OneLineChips(count: Int, gap: Dp, chips: @Composable () -> Unit, modifier: Modifier, arrow: @Composable (hidden: Int) -> Unit) {
    Layout({ chips(); for (hidden in 1..count) arrow(hidden) }, modifier) { measurables, constraints ->
        val g = gap.roundToPx()
        val avail = constraints.maxWidth
        val loose = Constraints(maxWidth = avail)
        val chipPlaces = measurables.take(count).map { it.measure(loose) }
        val arrows = measurables.drop(count)
        val widest = arrows.lastOrNull()?.maxIntrinsicWidth(Int.MAX_VALUE) ?: 0
        val fit = chipsThatFit(chipPlaces.map { it.width }, g, avail, widest).coerceAtLeast(1)
        val hiddenCount = count - fit
        val arrowPlace = if (hiddenCount > 0) arrows[hiddenCount - 1].measure(loose) else null
        val h = maxOf(chipPlaces.take(fit).maxOfOrNull { it.height } ?: 0, arrowPlace?.height ?: 0)
        layout(avail, h) {
            var x = 0
            chipPlaces.take(fit).forEach { it.placeRelative(x, (h - it.height) / 2); x += it.width + g }
            arrowPlace?.placeRelative(x, (h - arrowPlace.height) / 2)
        }
    }
}

/**
 * How many chips of [widths] (px, in order) show on one line of [available] px with [gap] between them. All fit: all of them,
 * and no arrow is needed. Otherwise the most whose widths, the gaps (one after each, the last one before the arrow) and the
 * [arrow] button fit; 0 when not even the first does.
 */
fun chipsThatFit(widths: List<Int>, gap: Int, available: Int, arrow: Int): Int {
    if (widths.isEmpty()) return 0
    if (widths.sum() + gap * (widths.size - 1) <= available) return widths.size
    var used = arrow
    var n = 0
    for (w in widths) {
        used += w + gap
        if (used > available) break
        n++
    }
    return n
}
