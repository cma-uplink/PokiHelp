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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private fun DrawScope.ring(shape: PixelCornerShape, outerInset: Float, innerInset: Float): Path =
    Path().apply {
        fillType = PathFillType.EvenOdd
        addPath(shape.path(size, density, outerInset))
        addPath(shape.path(size, density, innerInset))
    }

private fun DrawScope.drawBorder(shape: PixelCornerShape, width: Dp, color: Color) =
    drawPath(ring(shape, 0f, width.toPx()), color)

private fun DrawScope.drawShadow(shape: PixelCornerShape, offset: Dp, color: Color) {
    if (offset.value <= 0f) return
    val o = offset.toPx()
    translate(o, o) { drawPath(shape.path(size, density), color) }
}

private fun DrawScope.drawBevel(shape: PixelCornerShape, hi: Color, lo: Color, inset: Dp, thickness: Dp) {
    val a = inset.toPx()
    val b = a + thickness.toPx()
    val band = ring(shape, a, b)
    // Lo first, hi on top: hi wins the top-right and bottom-left corner cells.
    clipRect(0f, size.height - b, size.width, size.height) { drawPath(band, lo) }
    clipRect(size.width - b, 0f, size.width, size.height) { drawPath(band, lo) }
    clipRect(0f, 0f, size.width, b) { drawPath(band, hi) }
    clipRect(0f, 0f, b, size.height) { drawPath(band, hi) }
}

/** 2dp border that follows the stepped outline exactly (a filled ring, no stroke joins). */
fun Modifier.pixelBorder(width: Dp = 2.dp, color: Color, shape: PixelCornerShape): Modifier =
    drawBehind { drawBorder(shape, width, color) }

/** Same shape drawn offset +x/+y behind the element. No blur. */
fun Modifier.hardShadow(offset: Dp, color: Color, shape: PixelCornerShape): Modifier =
    drawBehind { drawShadow(shape, offset, color) }

/** Highlight on top + left, shade on bottom + right, drawn [inset] inside the edge. */
fun Modifier.pixelBevel(hi: Color, lo: Color, shape: PixelCornerShape, inset: Dp = 2.dp): Modifier =
    drawBehind { drawBevel(shape, hi, lo, inset, 2.dp) }

/**
 * Raised pixel surface: shadow, fill, bevel, border. [pressProgress] (0..1, from [rememberPixelPressed]) slides the
 * surface onto its shadow; [pressed] is the plain on/off form. Disabled: no shadow, no bevel, 45% opacity.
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
): Modifier = this
    .graphicsLayer {
        val t = shadowOffset.toPx() * pressProgress
        translationX = t
        translationY = t
        alpha = if (enabled) 1f else 0.45f
    }
    .drawBehind {
        if (enabled) drawShadow(shape, shadowOffset * (1f - pressProgress), shadowColor)
        drawPath(shape.path(size, density), fill)
        if (bevel && enabled) {
            val down = pressProgress >= 0.5f
            drawBevel(shape, if (down) bevelLo else bevelHi, if (down) bevelHi else bevelLo, 2.dp, 2.dp)
        }
        drawBorder(shape, 2.dp, borderColor)
    }

/** Convenience: border from the Material roles; shadow (cardShadow at 4dp+, else shadow) and bevel from [pokiColors] unless given. */
@Composable
fun Modifier.pixelSurface(
    shape: PixelCornerShape,
    fill: Color = MaterialTheme.colorScheme.surface,
    shadowOffset: Dp = 4.dp,
    bevel: Boolean = false,
    bevelHi: Color = Color.Unspecified,
    bevelLo: Color = Color.Unspecified,
    pressProgress: Float = 0f,
    enabled: Boolean = true,
): Modifier {
    val p = MaterialTheme.pokiColors
    return pixelSurface(
        shape, fill, MaterialTheme.colorScheme.outline, if (shadowOffset >= 4.dp) p.cardShadow else p.shadow,
        shadowOffset, bevel, bevelHi.takeOrElse { p.bevelHi }, bevelLo.takeOrElse { p.bevelLo },
        enabled = enabled, pressProgress = pressProgress,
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
