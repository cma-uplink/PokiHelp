package app.pokihelp.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** Dp to whole physical pixels (>= 1, 0 stays 0), the same snapping as [PixelCornerShape.stepPx]. */
internal fun Dp.snapPx(density: Float): Float =
    if (value <= 0f) 0f else max(1, (value * density).roundToInt()).toFloat()

private fun DrawScope.ring(shape: PixelCornerShape, outerInset: Float, innerInset: Float): Path =
    Path().apply {
        fillType = PathFillType.EvenOdd
        addPath(shape.path(size, density, outerInset))
        addPath(shape.path(size, density, innerInset))
    }

private fun DrawScope.drawBorder(shape: PixelCornerShape, width: Dp, color: Color) =
    drawPath(ring(shape, 0f, width.snapPx(density)), color)

private fun DrawScope.drawShadow(shape: PixelCornerShape, offset: Dp, color: Color) {
    if (offset.value <= 0f) return
    val o = offset.snapPx(density)
    translate(o, o) { drawPath(shape.path(size, density), color) }
}

/** The stepped side (spec §2.1): copies of the shape behind the surface, offsets snapped to whole pixels. */
private fun DrawScope.drawSlab(shape: PixelCornerShape, depth: SlabDepth, ramp: SlabRamp, pressProgress: Float) {
    for (l in slabLayers(depth, pressProgress)) {
        val color = when (l.role) { SlabRole.Step1 -> ramp.step1; SlabRole.Step2 -> ramp.step2; SlabRole.Outline -> ramp.outline }
        translate((l.dx * density).roundToInt().toFloat(), (l.dy * density).roundToInt().toFloat()) {
            drawPath(shape.path(size, density), color)
        }
    }
}

/** 3dp highlight band along the top, just inside the border. */
private fun DrawScope.drawTopHighlight(shape: PixelCornerShape, color: Color) {
    val b = PixelLines.outline.snapPx(density)
    clipPath(shape.path(size, density, b)) {
        drawRect(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Size(size.width, b + 3.dp.snapPx(density)))
    }
}

/** 1dp line just inside the border along the top (follows the stepped corners). */
private fun DrawScope.drawTopEdge(shape: PixelCornerShape, color: Color) {
    val b = PixelLines.outline.snapPx(density)
    clipPath(shape.path(size, density, b)) {
        drawRect(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Size(size.width, b + 1.dp.snapPx(density)))
    }
}

private fun DrawScope.drawBevel(shape: PixelCornerShape, hi: Color, lo: Color, inset: Dp, thickness: Dp) {
    val a = inset.snapPx(density)
    val b = a + thickness.snapPx(density)
    val d = (b + shape.steps * shape.stepPx(density)).coerceAtMost(minOf(size.width, size.height) / 2f)
    val w = size.width
    val h = size.height
    val band = ring(shape, a, b)
    // Hi on the top/left edges, lo everywhere else. The corner squares (side d, which covers the stair cells)
    // are split on their diagonal: top-left all hi, bottom-right all lo, top-right and bottom-left half each.
    val hiRegion = Path().apply {
        addRect(Rect(0f, 0f, w - d, b)); addRect(Rect(0f, 0f, b, h - d)); addRect(Rect(0f, 0f, d, d))
        moveTo(w - d, 0f); lineTo(w, 0f); lineTo(w - d, d); close()
        moveTo(0f, h - d); lineTo(d, h - d); lineTo(0f, h); close()
    }
    // Disjoint regions: the translucent colors must never stack.
    clipPath(hiRegion, ClipOp.Difference) { drawPath(band, lo) }
    clipPath(hiRegion) { drawPath(band, hi) }
}

/** 1dp ([PixelLines.outline]) border that follows the stepped outline exactly (a filled ring, no stroke joins). */
fun Modifier.pixelBorder(width: Dp = PixelLines.outline, color: Color, shape: PixelCornerShape): Modifier =
    drawBehind { drawBorder(shape, width, color) }

/** Same shape drawn offset +x/+y behind the element. No blur. */
fun Modifier.hardShadow(offset: Dp, color: Color, shape: PixelCornerShape): Modifier =
    drawBehind { drawShadow(shape, offset, color) }

/** Highlight on top + left, shade on bottom + right, drawn [inset] inside the edge. */
fun Modifier.pixelBevel(hi: Color, lo: Color, shape: PixelCornerShape, inset: Dp = PixelLines.outline): Modifier =
    drawBehind { drawBevel(shape, hi, lo, inset, PixelLines.outline) }

/**
 * Raised pixel surface: shadow, fill, bevel, border. [pressProgress] (0..1, from [rememberPixelPressed]) slides the
 * surface onto its shadow; [pressed] is the plain on/off form. Disabled: no shadow, no bevel, 45% opacity.
 * With [depth] and [ramp], the side is a stepped slab (spec §2.1) instead of the hard shadow and bevel.
 * [edgeColor] draws a 1dp line inside the top border; [glowColor] a hard 1dp ring outside it (spec §8).
 */
fun Modifier.pixelSurface(
    shape: PixelCornerShape,
    fill: Color,
    borderColor: Color,
    shadowColor: Color,
    shadowOffset: Dp,
    bevel: Boolean,
    bevelHi: Color,
    bevelLo: Color,
    pressed: Boolean = false,
    enabled: Boolean = true,
    pressProgress: Float = if (pressed) 1f else 0f,
    depth: SlabDepth = SlabDepth.None,
    ramp: SlabRamp? = null,
    edgeColor: Color = Color.Unspecified,
    glowColor: Color = Color.Unspecified,
): Modifier {
    val slab = depth != SlabDepth.None && ramp != null
    return this
        .graphicsLayer {
            if (slab) {
                val (tx, ty) = slabTravel(depth)
                translationX = (tx * density * pressProgress).roundToInt().toFloat()
                translationY = (ty * density * pressProgress).roundToInt().toFloat()
            } else {
                val t = (shadowOffset.snapPx(density) * pressProgress).roundToInt().toFloat()
                translationX = t
                translationY = t
            }
            alpha = if (enabled) 1f else 0.45f
        }
        .drawBehind {
            if (enabled) { if (slab) drawSlab(shape, depth, ramp!!, pressProgress) else drawShadow(shape, shadowOffset * (1f - pressProgress), shadowColor) }
            drawPath(shape.path(size, density), fill)
            if (slab && enabled) drawTopHighlight(shape, if (pressProgress >= 0.5f) ramp!!.step1 else ramp!!.hi)
            else if (bevel && enabled) {
                val down = pressProgress >= 0.5f
                drawBevel(shape, if (down) bevelLo else bevelHi, if (down) bevelHi else bevelLo, PixelLines.outline, PixelLines.outline)
            }
            if (enabled && edgeColor.isSpecified && pressProgress < 0.5f) drawTopEdge(shape, edgeColor)
            drawBorder(shape, PixelLines.outline, borderColor)
            // Hard 1dp ring outside the border, stepped like the shape: no blur.
            if (enabled && glowColor.isSpecified) drawPath(ring(shape, -(1.dp.snapPx(density)), 0f), glowColor)
        }
}

/** Convenience: border from the Material roles; shadow ([pokiColors] shadow unless [shadowColor] is given; cards pass cardShadow) and bevel from [pokiColors]. */
@Composable
fun Modifier.pixelSurface(
    shape: PixelCornerShape,
    fill: Color = MaterialTheme.colorScheme.surface,
    shadowColor: Color = Color.Unspecified,
    shadowOffset: Dp = 4.dp,
    bevel: Boolean = false,
    bevelHi: Color = Color.Unspecified,
    bevelLo: Color = Color.Unspecified,
    pressProgress: Float = 0f,
    enabled: Boolean = true,
    depth: SlabDepth = SlabDepth.None,
    edgeColor: Color = Color.Unspecified,
): Modifier {
    val p = MaterialTheme.pokiColors
    return pixelSurface(
        shape, fill, MaterialTheme.colorScheme.outline, shadowColor.takeOrElse { p.shadow },
        shadowOffset, bevel, bevelHi.takeOrElse { p.bevelHi }, bevelLo.takeOrElse { p.bevelLo },
        enabled = enabled, pressProgress = pressProgress,
        depth = depth, ramp = if (depth == SlabDepth.None) null else slabRampFor(fill), edgeColor = edgeColor,
    )
}

/**
 * Press progress 0..1 for [pixelSurface]: snaps in over 60ms in 2 steps, releases over 80ms; instant under reduced motion.
 */
@Composable
fun rememberPixelPressed(interactionSource: InteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = rememberReducedMotion()
    val p by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = when {
            reduced -> snap()
            pressed -> tween(PokiMotion.pressInMs, easing = PokiMotion.stepEasing(PokiMotion.pressSteps))
            else -> tween(PokiMotion.releaseMs, easing = PokiMotion.stepEasing(PokiMotion.pressSteps))
        },
        label = "pixelPressed",
    )
    return p
}
