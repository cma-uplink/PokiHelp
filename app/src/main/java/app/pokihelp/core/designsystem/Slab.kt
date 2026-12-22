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

/** Colours for a slab's top highlight and bottom step; [outline] is the 1dp line above the step. */
@Immutable
data class SlabRamp(val hi: Color, val step: Color, val outline: Color)

enum class SlabRole { Highlight, Face, Line, Step }

/** One horizontal band of the slab, in dp from the top of the box. */
data class SlabBand(val top: Float, val bottom: Float, val role: SlabRole)

/**
 * Inside the 1dp border, from the top: 1dp highlight, the face, a 1dp line, then the 3dp step.
 * Pressed, the step turns the line colour (one band) and the face is as tall as before.
 */
fun slabBands(heightDp: Float, pressed: Boolean): List<SlabBand> {
    val line = heightDp - 1f - Slab.edge.value - 1f
    val face = SlabBand(1f, 2f, SlabRole.Highlight) to SlabBand(2f, line, SlabRole.Face)
    return if (pressed) listOf(face.first, face.second, SlabBand(line, heightDp - 1f, SlabRole.Line))
    else listOf(face.first, face.second, SlabBand(line, line + 1f, SlabRole.Line), SlabBand(line + 1f, heightDp - 1f, SlabRole.Step))
}

/** For fills without a spec ramp: the step blends 30% of the way to the outline. */
fun derivedSlabRamp(fill: Color, outline: Color, hi: Color): SlabRamp =
    SlabRamp(hi, lerp(fill, outline, 0.30f), outline)

/** Spec ramp for the raised fill and the gold accent, a derived ramp for anything else. */
@Composable
fun slabRampFor(fill: Color): SlabRamp = slabRampFor(fill, MaterialTheme.pokiColors, MaterialTheme.colorScheme)

internal fun slabRampFor(fill: Color, p: PokiExtendedColors, c: ColorScheme): SlabRamp = when (fill) {
    p.raisedFill -> SlabRamp(p.slabHi, p.slabStep, c.outline)
    c.primaryContainer, c.primary -> SlabRamp(p.accentHi, p.accentStep, c.outline)
    else -> derivedSlabRamp(fill, c.outline, p.bevelHi)
}

/** Existing hard-shadow sizes map onto the slab: any shadow is raised. */
fun depthForShadow(shadow: Dp): SlabDepth = if (shadow.value > 0f) SlabDepth.Raised else SlabDepth.None

/** Where a raised surface's content sits: [bottom] is the fixed edge padding, [shift] moves it down while pressed. Neither changes the measured size. */
data class SlabInsets(val bottom: Dp, val shift: Dp)

fun slabInsets(raised: Boolean, pressed: Boolean): SlabInsets =
    if (!raised) SlabInsets(0.dp, 0.dp) else SlabInsets(Slab.edge, if (pressed) Slab.edge else 0.dp)

/** Fill, border and ink of a surface. */
data class SurfaceLook(val fill: Color, val border: Color, val content: Color)

/** A disabled control is a quiet tile (wardeko.css `.off`): no slab, no fade. */
internal fun disabledLook(c: ColorScheme): SurfaceLook = SurfaceLook(c.surfaceContainerHigh, c.outlineVariant, c.onSurfaceVariant)
