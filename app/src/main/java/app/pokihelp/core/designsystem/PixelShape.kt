package app.pokihelp.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

enum class PixelCorners { All, Top, Bottom }

/** Stepped (staircase) corners: each cut corner has [steps] stairs of [stepDp], snapped to whole physical pixels. */
@Immutable
class PixelCornerShape(
    val stepDp: androidx.compose.ui.unit.Dp,
    val steps: Int,
    val corners: PixelCorners = PixelCorners.All,
) : Shape {
    /** Step size in whole physical pixels (>= 1). */
    fun stepPx(density: Float): Float = max(1, (stepDp.value * density).roundToInt()).toFloat()

    /** Clockwise polygon of a w x h box, optionally inset by [inset] px on every side. */
    fun points(w: Float, h: Float, density: Float, inset: Float = 0f): List<Offset> {
        val s = stepPx(density)
        val rw = w - 2 * inset
        val rh = h - 2 * inset
        // Shrink stairs if the box is too small, keeping whole-pixel steps.
        val n = minOf(steps, floor(minOf(rw, rh) / 2f / s).toInt()).coerceAtLeast(0)
        val tl = listOf(Offset(0f, n * s)) + (1..n).flatMap { i -> listOf(Offset(i * s, (n - i + 1) * s), Offset(i * s, (n - i) * s)) }
        val top = corners != PixelCorners.Bottom
        val bottom = corners != PixelCorners.Top
        val out = ArrayList<Offset>()
        if (top) out += tl else out += Offset(0f, 0f)
        if (top) out += tl.map { Offset(rw - it.x, it.y) }.reversed() else out += Offset(rw, 0f)
        if (bottom) out += tl.map { Offset(rw - it.x, rh - it.y) } else out += Offset(rw, rh)
        if (bottom) out += tl.map { Offset(it.x, rh - it.y) }.reversed() else out += Offset(0f, rh)
        return out.map { Offset(it.x + inset, it.y + inset) }
    }

    fun path(size: Size, density: Float, inset: Float = 0f): Path = Path().apply {
        val p = points(size.width, size.height, density, inset)
        if (p.isNotEmpty()) {
            moveTo(p[0].x, p[0].y)
            for (i in 1 until p.size) lineTo(p[i].x, p[i].y)
            close()
        }
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(path(size, density.density))
}

object PixelShapes {
    val c2 = PixelCornerShape(2.dp, 1)
    val c4 = PixelCornerShape(2.dp, 2)
    val c6 = PixelCornerShape(2.dp, 3)
    val c8 = PixelCornerShape(4.dp, 2)
    val c8Top = PixelCornerShape(4.dp, 2, PixelCorners.Top)
    val c8Bottom = PixelCornerShape(4.dp, 2, PixelCorners.Bottom)
}

/** Whole-number scale for pixel art: k = max(1, floor(targetDp * density / artPx)). */
fun pixelScale(targetDp: Float, density: Float, artPx: Int): Int =
    max(1, floor(targetDp * density / artPx).toInt())
