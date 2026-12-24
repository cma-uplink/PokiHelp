package app.pokihelp.core.designsystem

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** Dp to whole physical pixels (>= 1, 0 stays 0), the same snapping as [PixelCornerShape.stepPx]. */
internal fun Dp.snapPx(density: Float): Float =
    if (value <= 0f) 0f else max(1, (value * density).roundToInt()).toFloat()

// Shared with every same-size tile (see [sharedRing]): built once, not on every draw.
private fun DrawScope.ring(shape: PixelCornerShape, outerInset: Float, innerInset: Float): Path =
    shape.sharedRing(size, density, outerInset, innerInset)

private fun DrawScope.drawBorder(shape: PixelCornerShape, width: Dp, color: Color) =
    drawPath(ring(shape, 0f, width.snapPx(density)), color)

/** The slab bands, clipped to the shape inside the border. Band edges snap to whole pixels. */
private fun DrawScope.drawSlab(shape: PixelCornerShape, ramp: SlabRamp, pressed: Boolean) {
    val b = PixelLines.outline.snapPx(density)
    clipPath(shape.sharedPath(size, density, b)) {
        for (band in slabBands(size.height / density, pressed)) {
            val color = when (band.role) {
                SlabRole.Highlight -> ramp.hi
                SlabRole.Face -> continue
                SlabRole.Line -> ramp.outline
                SlabRole.Step -> ramp.step
            }
            val top = (band.top * density).roundToInt().toFloat()
            val bottom = (band.bottom * density).roundToInt().toFloat()
            drawRect(color, Offset(0f, top), Size(size.width, bottom - top))
        }
    }
}

/** 1dp ([PixelLines.outline]) border that follows the stepped outline exactly (a filled ring, no stroke joins). */
fun Modifier.pixelBorder(width: Dp = PixelLines.outline, color: Color, shape: PixelCornerShape): Modifier =
    drawBehind { drawBorder(shape, width, color) }

/**
 * Pixel surface: fill, then (when [depth] is raised and [enabled]) the slab inside the box, then the 1dp border.
 * Pressed, the step turns the line colour and the content moves down by the edge without resizing. The content keeps the edge as
 * bottom padding, enabled or not. [pressed] swaps at once, with no animation. A disabled surface has no slab: callers pass its quiet colours.
 */
fun Modifier.pixelSurface(
    shape: PixelCornerShape,
    fill: Color,
    borderColor: Color,
    pressed: Boolean = false,
    enabled: Boolean = true,
    depth: SlabDepth = SlabDepth.None,
    ramp: SlabRamp? = null,
): Modifier {
    val slab = depth == SlabDepth.Raised && ramp != null && enabled
    return then(PixelSurfaceElement(shape, fill, borderColor, if (slab) ramp else null, pressed)).then(if (depth == SlabDepth.Raised && ramp != null) {
        val inset = slabInsets(raised = true, pressed = pressed && enabled)
        // The press moves the content only; the size stays the same so nothing around it jumps.
        Modifier.padding(bottom = inset.bottom).offset { IntOffset(0, inset.shift.roundToPx()) }
    } else Modifier)
}

/**
 * The surface's drawing as a modifier node: an equal element (same shape, colours, ramp, press) is skipped on recomposition,
 * and the frame paths come from the shared cache, so a redraw builds no paths. Draws what the old drawBehind drew, in order.
 */
private data class PixelSurfaceElement(
    val shape: PixelCornerShape, val fill: Color, val borderColor: Color, val ramp: SlabRamp?, val pressed: Boolean,
) : ModifierNodeElement<PixelSurfaceNode>() {
    override fun create() = PixelSurfaceNode(shape, fill, borderColor, ramp, pressed)
    override fun update(node: PixelSurfaceNode) {
        node.shape = shape; node.fill = fill; node.borderColor = borderColor; node.ramp = ramp; node.pressed = pressed
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() { name = "pixelSurface" }
}

private class PixelSurfaceNode(
    var shape: PixelCornerShape, var fill: Color, var borderColor: Color, var ramp: SlabRamp?, var pressed: Boolean,
) : Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() {
        drawPath(shape.sharedPath(size, density), fill)
        ramp?.let { drawSlab(shape, it, pressed) }
        drawBorder(shape, PixelLines.outline, borderColor)
        drawContent()
    }
}

/** Convenience: border from the Material roles; the ramp comes from [slabRampFor]. */
@Composable
fun Modifier.pixelSurface(
    shape: PixelCornerShape,
    fill: Color = MaterialTheme.colorScheme.surface,
    pressed: Boolean = false,
    enabled: Boolean = true,
    depth: SlabDepth = SlabDepth.None,
): Modifier = pixelSurface(
    shape, fill, MaterialTheme.colorScheme.outline, pressed = pressed, enabled = enabled,
    depth = depth, ramp = if (depth == SlabDepth.None) null else slabRampFor(fill),
)

/** True while the surface is pressed: the slab swaps at once, with no animation. */
@Composable
fun rememberPixelPressed(interaction: InteractionSource): Boolean {
    val pressed by interaction.collectIsPressedAsState()
    return pressed
}
