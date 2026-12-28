package app.pokihelp.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Flat, or raised on the one 3dp slab edge (wardeko.css `.slab`). */
enum class SlabDepth { None, Raised }

/** The slab's own geometry. The edge sits inside the box; nothing is drawn outside it. */
object Slab { val edge = 3.dp }

/** Colours of a slab's bottom step and, on gold only, the 1dp light line along its top ([hi]). */
@Immutable
data class SlabRamp(val step: Color, val hi: Color? = null)

enum class SlabRole { Highlight, Face, Step }

/** One horizontal band of the slab, in dp from the top of the box. */
data class SlabBand(val top: Float, val bottom: Float, val role: SlabRole)

/**
 * Inside the 1dp border, from the top: a 1dp highlight when [lit] (gold), the face, then the 3dp step.
 * Pressed, the box itself starts 3dp lower and is only its face: no highlight, no step, and the bottom edge stays put.
 */
fun slabBands(heightDp: Float, pressed: Boolean, lit: Boolean = false): List<SlabBand> {
    if (pressed) return listOf(SlabBand(Slab.edge.value + 1f, heightDp - 1f, SlabRole.Face))
    val step = heightDp - 1f - Slab.edge.value
    val top = if (lit) 2f else 1f
    return listOfNotNull(
        if (lit) SlabBand(1f, 2f, SlabRole.Highlight) else null,
        SlabBand(top, step, SlabRole.Face), SlabBand(step, heightDp - 1f, SlabRole.Step),
    )
}

/** For fills without a spec ramp: the step blends 30% of the way to the outline. */
fun derivedSlabRamp(fill: Color, outline: Color): SlabRamp = SlabRamp(lerp(fill, outline, 0.30f))

/** Spec ramp for the raised fill and the gold accent; a selected (ink) fill has no visible step; a derived ramp for anything else. */
@Composable
fun slabRampFor(fill: Color): SlabRamp = slabRampFor(fill, MaterialTheme.pokiColors, MaterialTheme.colorScheme)

internal fun slabRampFor(fill: Color, p: PokiExtendedColors, c: ColorScheme): SlabRamp = when (fill) {
    p.raisedFill -> SlabRamp(p.slabStep)
    c.primaryContainer, c.primary -> SlabRamp(p.accentStep, p.accentHi)
    c.inverseSurface -> SlabRamp(fill)
    else -> derivedSlabRamp(fill, c.outline)
}

/** Existing hard-shadow sizes map onto the slab: any shadow is raised. */
fun depthForShadow(shadow: Dp): SlabDepth = if (shadow.value > 0f) SlabDepth.Raised else SlabDepth.None

/** Where a raised surface's content sits: [bottom] is the fixed edge padding, [shift] moves it down while pressed. Neither changes the measured size. */
data class SlabInsets(val bottom: Dp, val shift: Dp)

fun slabInsets(raised: Boolean, pressed: Boolean): SlabInsets =
    if (!raised) SlabInsets(0.dp, 0.dp) else SlabInsets(Slab.edge, if (pressed) Slab.edge else 0.dp)

/** Fill, border and ink of a surface. */
data class SurfaceLook(val fill: Color, val border: Color, val content: Color)

/** A disabled control is a quiet tile (the design's `.btn.dis`): container mid, a soft edge, soft ink, no step. */
internal fun disabledLook(c: ColorScheme): SurfaceLook = SurfaceLook(c.surfaceContainer, c.outlineVariant, c.onSurfaceVariant)
