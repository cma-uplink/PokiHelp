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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Bitto's own Physical / Special / Status badges, drawn on the same pixel grids (16, 24, 32) and at the same whole-number
 * scales as [TypeIcons]: a 1dp square ink edge, one flat fill in the category colour and the glyph in ink inside the fill. Our own drawing, from the scout's adventure kit: a sword
 * (Physical), a wizard's hat (Special) and a spell scroll (Status). Nothing here follows the games' own category marks.
 */
internal object CategoryBadgeArt {
    // Glyph shapes in a 0..100 box, sampled at pixel centres like the type symbols.
    private val root2 = sqrt(2.0)

    /** A sword pointing up and right: blade with a pointed tip, crossguard, grip and round pommel. */
    internal val sword: Shape = { x, y ->
        val a = ((x - 50) - (y - 50)) / root2 // along the blade, hilt (−) to tip (+)
        val p = ((x - 50) + (y - 50)) / root2 // across it
        (a in -6.0..56.0 && abs(p) <= 11 * minOf(1.0, (64 - a) / 16)) || (a in -19.0..-6.0 && abs(p) <= 30) ||
            (a in -40.0..-19.0 && abs(p) <= 8) || hypot(a + 47, p) <= 12
    }

    /** Four points on the axes, pinched between them: the star cut into the hat. */
    private fun star4(cx: Double, cy: Double, outer: Double, inner: Double): Shape = { x, y ->
        val r = hypot(x - cx, y - cy)
        val k = abs(cos(2 * atan2(y - cy, x - cx)))
        r <= outer && r <= inner + (outer - inner) * k * k
    }
    private val hatStar = star4(48.0, 55.0, 11.0, 4.0)

    /** A wizard's hat: a wide brim and a cone whose tip leans right, with a small star cut out of it on the larger grids. */
    internal val hat: Shape = { x, y ->
        val brim = ((x - 50) / 50).let { it * it } + ((y - 84) / 11).let { it * it } <= 1
        val t = (80 - y) / 72 // 0 at the cone's base, 1 at its tip
        val cone = y in 8.0..80.0 && abs(x - (50 + 20 * t * t)) <= 30 * (1 - t) + 3 && !(y in 46.0..64.0 && hatStar(x, y))
        brim || cone
    }

    /** A spell scroll: the two rolled ends, the sheet's top and bottom edges, and two lines of writing. (Not a flask: Poison's type mark is one.) */
    internal val scroll: Shape = { x, y ->
        (abs(x - 16) <= 9 && y in 14.0..86.0) || (abs(x - 84) <= 9 && y in 14.0..86.0) ||
            (x in 16.0..84.0 && (y in 22.0..30.0 || y in 70.0..78.0 || (y in 40.0..47.0 && x in 32.0..70.0) || (y in 54.0..61.0 && x in 32.0..60.0)))
    }

    /** The three glyphs drawn by hand for the 16 grid, where the shapes above are too coarse. */
    private val sword16 = listOf(
        "............", "............", "........##..", ".......###..", "...#..###...", "...#####....",
        "....###.....", "...####.....", "..###.##....", ".###........", "..#.........", "............",
    )
    private val hat16 = listOf(
        "......##....", ".....####...", "....####....", "....#####...", "...######...", "...#######..",
        "..########..", "............", "############", ".##########.",
    )
    private val scroll16 = listOf(
        "............", "............", "..##....##..", "..########..", "..##....##..", "..########..",
        "..#####.##..", "..##....##..", "..########..", "..##....##..", "............", "............",
    )

    private fun glyph16(category: String): List<String> = PixelArt.centered(
        when (category) {
            "Physical" -> sword16
            "Special" -> hat16
            else -> scroll16
        },
        16,
    )

    private fun glyph(category: String): Shape = when (category) {
        "Physical" -> sword
        "Special" -> hat
        else -> scroll
    }

    /** [category]'s badge painted on the [grid] (16, 24 or 32), as ARGB rows: a square ink edge, a flat fill and the glyph in ink. */
    internal fun paint(category: String, grid: Int): Array<IntArray> {
        val fill = MoveCategoryColors.fill(category).toArgb(); val ink = MoveCategoryColors.OnTile.toArgb()
        val t = maxOf(1, grid / 16) // edge thickness in cells
        val g = glyph(category)
        val drawn = if (grid == 16) glyph16(category) else null
        val m = maxOf(grid * 3 / 16, 2 * t + 1) // margin round the glyph box on the finer grids
        val box = (grid - 2 * m).toDouble()
        return Array(grid) { y ->
            IntArray(grid) { x ->
                val edge = x < t || x >= grid - t || y < t || y >= grid - t
                val on = if (drawn != null) drawn[y][x] == '#'
                else x >= m && y >= m && x < grid - m && y < grid - m && g((x - m + 0.5) / box * 100, (y - m + 0.5) / box * 100)
                if (edge || on) ink else fill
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
