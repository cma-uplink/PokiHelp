package app.pokihelp.feature.speed

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.pokiType

internal val STAT_CELL = 48.dp

/** Scroll offset (px) that centres cell [index] in the viewport, kept inside the content. */
internal fun statScrollTarget(index: Int, cellPx: Int, viewportPx: Int, contentPx: Int): Int =
    (index * cellPx + cellPx / 2 - viewportPx / 2).coerceIn(0, (contentPx - viewportPx).coerceAtLeast(0))

/** True when the hint fits whole in the room left beside its button; otherwise it is dropped, never cut with an ellipsis. */
internal fun hintFits(remainingPx: Int, hintPx: Int): Boolean = remainingPx >= hintPx

/** One 48dp line: the stats as fixed 48dp cells that scroll sideways, keeping the selected one in view. */
@Composable
internal fun StatPicker(labels: List<String>, spoken: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val cellPx = with(LocalDensity.current) { STAT_CELL.roundToPx() }
    BoxWithConstraints(modifier.fillMaxWidth().height(STAT_CELL)) {
        val viewport = constraints.maxWidth
        // Plain scrollTo: no animation, so reduced motion needs nothing extra.
        LaunchedEffect(selected, viewport) { scroll.scrollTo(statScrollTarget(selected, cellPx, viewport, cellPx * labels.size)) }
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(c.surfaceContainerHighest, PixelShapes.c4).pixelBorder(color = c.outline, shape = PixelShapes.c4))
        Row(Modifier.horizontalScroll(scroll).selectableGroup()) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                Box(Modifier.width(STAT_CELL).height(STAT_CELL).selectable(on, role = Role.RadioButton, onClick = { onSelect(i) }), contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.matchParentSize().padding(Spacing.sm).background(c.primaryContainer, PixelShapes.c2).pixelBorder(color = c.outline, shape = PixelShapes.c2))
                    PixelText(label, style = MaterialTheme.pokiType.label, color = if (on) c.onPrimaryContainer else c.onSurfaceVariant, spokenText = spoken[i])
                }
            }
        }
    }
}

/** [main] with [hint] after it, only when the hint fits whole beside it. */
@Composable
internal fun WithHint(main: @Composable () -> Unit, hint: @Composable () -> Unit, gap: Int = 8, modifier: Modifier = Modifier) {
    Layout({ Box { main() }; Box { hint() } }, modifier) { (m, h), cs ->
        val mp = m.measure(cs.copy(minWidth = 0))
        val gapPx = gap.dp.roundToPx()
        val remaining = cs.maxWidth - mp.width - gapPx
        val hp = h.measure(Constraints())
        val show = hintFits(remaining, hp.width)
        layout(mp.width + if (show) gapPx + hp.width else 0, maxOf(mp.height, if (show) hp.height else 0)) {
            mp.placeRelative(0, (maxOf(mp.height, hp.height) - mp.height) / 2)
            if (show) hp.placeRelative(mp.width + gapPx, (maxOf(mp.height, hp.height) - hp.height) / 2)
        }
    }
}
