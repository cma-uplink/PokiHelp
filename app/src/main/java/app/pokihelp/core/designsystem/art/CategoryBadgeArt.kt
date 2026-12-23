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
 * Bitto's own Physical / Special / Status badges, drawn on the same pixel grids (16, 24, 32) and at the same whole-number
 * scales as [TypeIcons]. Bands are t = max(1, grid / 16) cells thick (2 on the 32 grid): a near-black ink outline with a
 * t x t notch clear at each corner; inside it t lit rows at the top and columns at the left, t dark rows at the bottom and
 * columns at the right, a flat fill, and the glyph in ink inside the fill. Our own drawing: a burst, a ringed orb and a half-filled circle.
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
        val t = maxOf(1, grid / 16) // band thickness in cells
        val m = maxOf(grid * 3 / 16, 2 * t + 1) // margin round the glyph box: clear of both bands
        val box = (grid - 2 * m).toDouble()
        return Array(grid) { y ->
            IntArray(grid) { x ->
                val edgeX = x < t || x >= grid - t; val edgeY = y < t || y >= grid - t
                when {
                    edgeX && edgeY -> 0
                    edgeX || edgeY -> ink
                    y < 2 * t -> light
                    y >= grid - 2 * t -> dark
                    x < 2 * t -> light
                    x >= grid - 2 * t -> dark
                    x >= m && y >= m && x < grid - m && y < grid - m && g((x - m + 0.5) / box * 100, (y - m + 0.5) / box * 100) -> ink
                    else -> fill
                }
            }
        }
    }

    private val bitmaps = ConcurrentHashMap<Triple<String, Int, Int>, ImageBitmap>()

    private fun key(category: String) = if (category == "Physical" || category == "Special") category else "Status"

    internal fun bitmap(category: String, grid: Int, k: Int): ImageBitmap = bitmaps.getOrPut(Triple(key(category), grid, k)) {
        Bitmap.createBitmap(TypeIcons.enlarged(paint(key(category), grid), k), grid * k, grid * k, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/** The badge for [category] at a whole-number pixel scale close to [size] (see [TypeIcons.fit]), never filtered. Decorative: name the category beside or on it. */
@Composable
internal fun CategoryBadge(category: String, modifier: Modifier = Modifier, size: Dp) {
    val density = LocalDensity.current.density
    val art = remember(category, size, density) { TypeIcons.fit(size.value, density).let { (grid, k) -> CategoryBadgeArt.bitmap(category, grid, k) } }
    val px = IntSize(art.width, art.height)
    Spacer(modifier.requiredSize(typeIconSide(size)).drawBehind { drawImage(art, dstSize = px, filterQuality = FilterQuality.None) })
}
