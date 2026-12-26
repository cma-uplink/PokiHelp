package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.round

/** The colour of a slim bar's stretch: the stat teal, Stat Points green, a nature's gain amber, its loss a faint red. */
@Composable
internal fun slimSegmentColor(kind: BarSegmentKind): Color {
    val p = MaterialTheme.pokiColors
    return when (kind) {
        BarSegmentKind.BASE -> p.value
        BarSegmentKind.SP -> p.success
        BarSegmentKind.NATURE_UP -> p.warning // the same amber as the raised number beside it
        BarSegmentKind.NATURE_DOWN -> MaterialTheme.colorScheme.error.copy(alpha = SLIM_LOSS_ALPHA)
    }
}

/** A nature's loss is drawn faint: it is what the stat would have had, not part of it. */
internal const val SLIM_LOSS_ALPHA = 0.45f

/**
 * The compact look's stat bar (the slot editor's Stat Points): a flat [height] strip, no border or hatching, the same parts as
 * [StatBar] ([statBarSegments]) in flat colours, on a [track] (the theme's track by default). It fills like [StatBar].
 */
@Composable
fun SlimStatBar(segments: List<BarSegment>, modifier: Modifier = Modifier, height: Dp = 4.dp, track: Color = Color.Unspecified) {
    val trackColor = if (track.isSpecified) track else MaterialTheme.pokiColors.track
    val colors = BarSegmentKind.entries.associateWith { slimSegmentColor(it) }
    val end = segments.maxOfOrNull { it.to } ?: 0f
    val shown = rememberBarFill(end)
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawRect(trackColor)
        val k = if (end > 0f) shown() / end else 0f
        if (k <= 0f) return@Canvas
        val w = size.width
        segments.forEach { s ->
            val x0 = minOf(w, round(w * s.from * k))
            val x1 = minOf(w, maxOf(round(w * s.to * k), x0 + 1f)) // a sliver still shows 1 px
            if (x1 > x0) drawRect(colors.getValue(s.kind), Offset(x0, 0f), Size(x1 - x0, size.height))
        }
    }
}

@Composable
internal fun SlimStatBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SlimStatBar(statBarSegments(150, 150, 150))
    SlimStatBar(statBarSegments(150, 182, 200))
    SlimStatBar(statBarSegments(150, 150, 135))
}

@Preview(showBackground = true) @Composable private fun SlimStatBarLight() = PokiHelpTheme(darkTheme = false) { Surface { SlimStatBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SlimStatBarDark() = PokiHelpTheme(darkTheme = true) { Surface { SlimStatBarSamples() } }
