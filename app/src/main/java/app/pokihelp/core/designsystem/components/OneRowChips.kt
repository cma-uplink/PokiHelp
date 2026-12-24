package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * [count] chips from [chips] (one node each) on one line, as many as fit in order; when they do not all fit, a [MoreChip] "+N"
 * with a down chevron follows, spoken [moreSpoken] (the hidden count), and [onMore] runs on a tap (open the rest: wrapped rows,
 * a panel or a sheet). The team slot editor's Most used lines are the reference.
 */
@Composable
fun OneRowChips(count: Int, moreSpoken: (hidden: Int) -> String, onMore: () -> Unit, modifier: Modifier = Modifier, gap: Dp = Spacing.sm, chips: @Composable () -> Unit) =
    OneLineChips(count, gap, chips, modifier) { hidden -> MoreChip("+$hidden", false, moreSpoken(hidden), onMore) }

/** The arrow chip at the end of a one-row chip line: "+N" and a down chevron, or the up chevron alone. A chip's height, a 48dp target. */
@Composable
fun MoreChip(label: String?, up: Boolean, spoken: String, onClick: () -> Unit) {
    PixelSurface(
        Modifier, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface,
        shadow = 2.dp, onClick = onClick, role = Role.Button, tileHeight = LocalDenseTokens.current.chipTile,
    ) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = narrowPad(10.dp, 8.dp), vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (label != null) PixelText(label, style = MaterialTheme.pokiType.tag.forLabel(label, LocalLabelGroupPixel.current), spokenText = spoken)
            PixelIcon(if (up) PixelIcons.chevronUp else PixelIcons.chevronDown, if (label == null) spoken else null)
        }
    }
}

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
