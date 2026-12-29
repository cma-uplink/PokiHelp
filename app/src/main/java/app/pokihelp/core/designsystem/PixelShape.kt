package app.pokihelp.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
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
        // Shrink stairs if the box is too small, keeping whole-pixel steps. n comes from the outer box so insets keep the same stairs.
        // An inset of whole steps takes that many stairs off the corner, so a border is equally thick along the stairs and the sides.
        val n = (minOf(steps, floor(minOf(w, h) / 2f / s).toInt()) - floor(inset / s).toInt()).coerceAtLeast(0)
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

    // The shared copy: clips and outlines only read their path.
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(sharedPath(size, density.density))
}

/** What a shared shape path is built from: equal shapes at the same size and density share one path. */
internal data class ShapePathKey(
    val stepDp: Float, val steps: Int, val corners: PixelCorners, val w: Float, val h: Float, val density: Float,
    val outerInset: Float, val innerInset: Float, val ring: Boolean,
)

internal fun PixelCornerShape.pathKey(size: Size, density: Float, inset: Float): ShapePathKey =
    ShapePathKey(stepDp.value, steps, corners, size.width, size.height, density, inset, 0f, ring = false)

internal fun PixelCornerShape.ringKey(size: Size, density: Float, outerInset: Float, innerInset: Float): ShapePathKey =
    ShapePathKey(stepDp.value, steps, corners, size.width, size.height, density, outerInset, innerInset, ring = true)

/** Every tile of one size shares its frame paths: they are built once, not on every draw. */
private val shapePaths = KeyedCache<ShapePathKey, Path>(capacity = 96)

/** [PixelCornerShape.path] from the shared cache. Read only: never add to or change the returned path. */
internal fun PixelCornerShape.sharedPath(size: Size, density: Float, inset: Float = 0f): Path =
    shapePaths.get(pathKey(size, density, inset)) { path(size, density, inset) }

/** The filled ring between the [outerInset] and [innerInset] outlines (even-odd), from the shared cache. Read only. */
internal fun PixelCornerShape.sharedRing(size: Size, density: Float, outerInset: Float, innerInset: Float): Path =
    shapePaths.get(ringKey(size, density, outerInset, innerInset)) {
        Path().apply {
            fillType = PathFillType.EvenOdd
            addPath(path(size, density, outerInset))
            addPath(path(size, density, innerInset))
        }
    }

/** HD (spec H1 §3): the same corner sizes as before (2, 4, 6, 8dp), built from 1dp stairs. */
object PixelShapes {
    val c2 = PixelCornerShape(1.dp, 2)
    val c4 = PixelCornerShape(1.dp, 4)
    val c6 = PixelCornerShape(1.dp, 6)
    val c8 = PixelCornerShape(1.dp, 8)
    val c8Top = PixelCornerShape(1.dp, 8, PixelCorners.Top)
    val c8Bottom = PixelCornerShape(1.dp, 8, PixelCorners.Bottom)
}
