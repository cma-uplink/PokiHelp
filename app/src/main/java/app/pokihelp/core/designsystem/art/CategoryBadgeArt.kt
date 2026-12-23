package app.pokihelp.core.designsystem.art

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import app.pokihelp.core.designsystem.MoveCategoryColors
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.hypot

/**
 * Bitto's own Physical / Special / Status badges, painted on the coarse 16-cell grid and enlarged by a whole-number scale
 * ([TypeIcons.enlarged]), so each cell is about 2 dp at 32 dp and the shading reads at phone size. A 1-cell near-black ink
 * outline with its four corner cells clear; inside it a lit top row and left column, a dark bottom row and right column,
 * a flat fill, and the glyph in ink. Our own drawing: a burst, a ringed orb and a half-filled circle.
 */
internal object CategoryBadgeArt {
    // Glyph shapes in a 0..100 box, sampled at pixel centres like the type symbols.
    private val burst: Shape = TypeIcons.star(8, 50.0, 50.0, 50.0, 29.0)
    private val orb: Shape = { x, y -> hypot(x - 50, y - 50).let { it in 38.0..50.0 || it <= 19.0 } }
    private val half: Shape = { x, y -> hypot(x - 50, y - 50).let { it <= 50.0 && (it >= 38.0 || x >= 50.0) } }

    private fun glyph(category: String): Shape = when (category) {
        "Physical" -> burst
        "Special" -> orb
        else -> half
    }

    /** [category]'s badge painted on the [grid] (16, 24 or 32), as ARGB rows; 0 is clear. */
    internal fun paint(category: String, grid: Int): Array<IntArray> {
        val s = MoveCategoryColors.shade(category)
        val fill = s.fill.toArgb(); val light = s.light.toArgb(); val dark = s.dark.toArgb(); val ink = MoveCategoryColors.OnTile.toArgb()
        val g = glyph(category)
        val m = grid * 3 / 16 // margin round the glyph box
        val box = (grid - 2 * m).toDouble()
        val last = grid - 1
        return Array(grid) { y ->
            IntArray(grid) { x ->
                val edgeX = x == 0 || x == last; val edgeY = y == 0 || y == last
                when {
                    edgeX && edgeY -> 0
                    edgeX || edgeY -> ink
                    y == 1 -> light
                    y == last - 1 -> dark
                    x == 1 -> light
                    x == last - 1 -> dark
                    x >= m && y >= m && x < grid - m && y < grid - m && g((x - m + 0.5) / box * 100, (y - m + 0.5) / box * 100) -> ink
                    else -> fill
                }
            }
        }
    }

    private val bitmaps = ConcurrentHashMap<Triple<String, Int, Int>, ImageBitmap>()

    private fun key(category: String) = if (category == "Physical" || category == "Special") category else "Status"

    /** Device pixels per cell: the biggest whole number within 15% over [targetDp] on the 16 grid, at least 1. */
    internal fun scale(targetDp: Float, density: Float): Int = maxOf(1, (targetDp * density * 1.15f).toInt() / GRID)

    internal const val GRID = 16

    internal fun bitmap(category: String, grid: Int, k: Int): ImageBitmap = bitmaps.getOrPut(Triple(key(category), grid, k)) {
        Bitmap.createBitmap(TypeIcons.enlarged(paint(key(category), grid), k), grid * k, grid * k, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/** The badge for [category] on the 16-cell grid at a whole-number pixel scale close to [size] (see [CategoryBadgeArt.scale]), never filtered. Decorative: name the category beside or on it. */
@Composable
internal fun CategoryBadge(category: String, modifier: Modifier = Modifier, size: Dp) {
    val density = LocalDensity.current.density
    val art = remember(category, size, density) { CategoryBadgeArt.bitmap(category, CategoryBadgeArt.GRID, CategoryBadgeArt.scale(size.value, density)) }
    val px = IntSize(art.width, art.height)
    Spacer(modifier.requiredSize(with(LocalDensity.current) { art.width.toDp() }).drawBehind { drawImage(art, dstSize = px, filterQuality = FilterQuality.None) })
}
