package app.pokihelp.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** How thick a raised surface's stepped side is (spec §2.1). Low: chips and small controls. High: cards and buttons. */
enum class SlabDepth { None, Low, High }

enum class SlabRole { Step1, Step2, Outline }

/** Colours for a slab's top highlight and side steps. */
@Immutable
data class SlabRamp(val hi: Color, val step1: Color, val step2: Color, val outline: Color)

/** One copy of the surface's shape drawn behind it, offset by ([dx], [dy]) dp. */
data class SlabLayer(val dx: Float, val dy: Float, val role: SlabRole)

/** HD (spec §2): each outline sits 1dp beyond the layer in front of it, so it shows as a 1dp ink line. */
private val HIGH = listOf(
    SlabLayer(4f, 8f, SlabRole.Outline), SlabLayer(4f, 7f, SlabRole.Step2),
    SlabLayer(2f, 4f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1),
)
private val LOW = listOf(SlabLayer(2f, 4f, SlabRole.Outline), SlabLayer(1f, 3f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1))

/** How far (dp, x to y) a fully pressed slab moves: it lands 2dp above its deepest layer. */
fun slabTravel(depth: SlabDepth): Pair<Float, Float> = when (depth) {
    SlabDepth.None -> 0f to 0f
    SlabDepth.Low -> 2f to 2f
    SlabDepth.High -> 4f to 6f
}

/**
 * Layers back to front, relative to the surface after it has moved by [pressProgress] × [slabTravel].
 * A layer is kept only while it still shows below the surface (dy > 0 and dx >= 0).
 */
fun slabLayers(depth: SlabDepth, pressProgress: Float): List<SlabLayer> {
    val base = when (depth) { SlabDepth.None -> return emptyList(); SlabDepth.Low -> LOW; SlabDepth.High -> HIGH }
    val (tx, ty) = slabTravel(depth)
    return base.map { it.copy(dx = it.dx - tx * pressProgress, dy = it.dy - ty * pressProgress) }
        .filter { it.dy > 0f && it.dx >= 0f }
}

/** For fills without a spec ramp: steps blend 30% and 55% of the way to the outline. */
fun derivedSlabRamp(fill: Color, outline: Color, hi: Color): SlabRamp =
    SlabRamp(hi, lerp(fill, outline, 0.30f), lerp(fill, outline, 0.55f), outline)

/** Spec ramp for the card fill and the gold accent, a derived ramp for anything else. */
@Composable
fun slabRampFor(fill: Color): SlabRamp = slabRampFor(fill, MaterialTheme.pokiColors, MaterialTheme.colorScheme)

internal fun slabRampFor(fill: Color, p: PokiExtendedColors, c: ColorScheme): SlabRamp = when (fill) {
    p.slabFill -> SlabRamp(p.slabHi, p.slabStep1, p.slabStep2, c.outline)
    c.primaryContainer, c.primary -> SlabRamp(p.accentHi, p.accentStep1, p.accentStep2, c.outline)
    else -> derivedSlabRamp(fill, c.outline, p.bevelHi)
}

/** Existing hard-shadow sizes map onto slab levels: 0dp flat, up to 2dp Low, more High. */
fun depthForShadow(shadow: androidx.compose.ui.unit.Dp): SlabDepth = when {
    shadow.value <= 0f -> SlabDepth.None
    shadow.value <= 2f -> SlabDepth.Low
    else -> SlabDepth.High
}
