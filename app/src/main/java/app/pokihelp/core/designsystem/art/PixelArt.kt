package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** Grid-of-characters to whole-pixel ImageVector DSL. '.' is transparent. */
object PixelArt {
    /** Builds a vector whose viewport is the grid size in px and default size is the grid size in dp (1x). */
    fun grid(name: String, rows: List<String>, palette: Map<Char, Color>): ImageVector {
        require(rows.isNotEmpty()) { "$name: empty grid" }
        val w = rows[0].length
        require(w > 0 && rows.all { it.length == w }) { "$name: rows must all have the same length" }
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = w.dp,
            defaultHeight = rows.size.dp,
            viewportWidth = w.toFloat(),
            viewportHeight = rows.size.toFloat(),
        )
        val used = rows.flatMap { it.toList() }.filter { it != '.' }.distinct()
        for (ch in used) {
            val color = requireNotNull(palette[ch]) { "$name: no palette color for '$ch'" }
            builder.path(fill = SolidColor(color)) {
                rows.forEachIndexed { y, row ->
                    var x = 0
                    while (x < w) {
                        if (row[x] != ch) { x++; continue }
                        val start = x
                        while (x < w && row[x] == ch) x++
                        moveTo(start.toFloat(), y.toFloat())
                        horizontalLineToRelative((x - start).toFloat())
                        verticalLineToRelative(1f)
                        horizontalLineToRelative(-(x - start).toFloat())
                        close()
                    }
                }
            }
        }
        return builder.build()
    }

    /** Side of the HD icon grid (spec H2): 32 art px, twice as fine as the 16 grid. */
    const val ICON_GRID = 32

    /** Single-colour icon: black so callers tint it. Art is centred on a [size] x [size] grid. */
    fun icon(name: String, rows: List<String>, size: Int = 16): ImageVector =
        grid(name, centered(rows, size), mapOf('#' to Color.Black))

    /** Integer scale k = max(1, floor(targetDp * density / artPx)). */
    fun integerScale(artPx: Int, targetDp: Float, density: Float): Int =
        maxOf(1, floor(targetDp * density / artPx + 1e-4f).toInt())

    /** Nearest whole scale k = max(1, round(targetDp * density / artPx)): for glyphs that keep their layout size and may overhang into their own margin. */
    fun nearestScale(artPx: Int, targetDp: Float, density: Float): Int =
        maxOf(1, kotlin.math.round(targetDp * density / artPx).toInt())

    /** Physical px that [artPx]-grid art draws at in [targetDp]: the nearest whole scale for glyphs, the largest that fits for images. */
    fun drawnPx(artPx: Int, targetDp: Float, density: Float, nearest: Boolean): Int =
        artPx * if (nearest) nearestScale(artPx, targetDp, density) else integerScale(artPx, targetDp, density)

    /**
     * HD spec H2 ruling 1: draw the finer [hdPx] twin in place of the [smallPx] art only when it comes out at least as big,
     * and no further past the box than today allows (half a small-grid step for glyphs, nothing for images).
     */
    fun useHd(smallPx: Int, hdPx: Int, targetDp: Float, density: Float, nearest: Boolean): Boolean {
        val hd = drawnPx(hdPx, targetDp, density, nearest)
        val limit = targetDp * density + if (nearest) smallPx / 2f else 0f
        return hd >= drawnPx(smallPx, targetDp, density, nearest) && hd <= limit + 1e-3f
    }

    internal fun centered(rows: List<String>, size: Int): List<String> {
        val w = rows.firstOrNull()?.length ?: 0
        require(rows.all { it.length == w }) { "rows must all have the same length" }
        require(w in 1..size && rows.size in 1..size) { "art ${w}x${rows.size} does not fit ${size}x$size" }
        val left = (size - w) / 2
        val top = (size - rows.size) / 2
        val blank = ".".repeat(size)
        return List(size) { y ->
            val r = y - top
            if (r in rows.indices) ".".repeat(left) + rows[r] + ".".repeat(size - w - left) else blank
        }
    }

    internal fun shape(w: Int, h: Int, f: (Int, Int) -> Boolean): List<String> =
        List(h) { y -> String(CharArray(w) { x -> if (f(x, y)) '#' else '.' }) }

    /** A four-point twinkle around ([centre], [centre]), its points [centre] px long: full enough in the body to be drawn as an outline too. */
    internal fun twinkle(centre: Double): (Int, Int) -> Boolean =
        { x, y -> (abs(x - centre) / (centre + 0.5)).pow(0.72) + (abs(y - centre) / (centre + 0.5)).pow(0.72) <= 1.0 }

    internal fun outlineShape(w: Int, h: Int, f: (Int, Int) -> Boolean): List<String> =
        shape(w, h) { x, y ->
            fun on(a: Int, b: Int) = a in 0 until w && b in 0 until h && f(a, b)
            on(x, y) && !(on(x - 1, y) && on(x + 1, y) && on(x, y - 1) && on(x, y + 1))
        }

    /** The pixels of [f] within [stroke] px (Chebyshev) of a clear pixel or the edge: the shape drawn as a [stroke]-px outline. */
    internal fun strokeShape(w: Int, h: Int, stroke: Int, f: (Int, Int) -> Boolean): List<String> =
        shape(w, h) { x, y ->
            fun on(a: Int, b: Int) = a in 0 until w && b in 0 until h && f(a, b)
            on(x, y) && (-stroke..stroke).any { dy -> (-stroke..stroke).any { dx -> !on(x + dx, y + dy) } }
        }

    internal fun transpose(rows: List<String>): List<String> =
        List(rows[0].length) { x -> String(CharArray(rows.size) { y -> rows[y][x] }) }

    /** n x n dilation: a 1px line drawing becomes n art px thick (n - 1 px wider and taller). */
    internal fun dilate(rows: List<String>, n: Int): List<String> {
        val h = rows.size; val w = rows[0].length
        fun on(x: Int, y: Int) = y in 0 until h && x in 0 until w && rows[y][x] == '#'
        return List(h + n - 1) { y ->
            String(CharArray(w + n - 1) { x -> if ((0 until n).any { dy -> (0 until n).any { dx -> on(x - dx, y - dy) } }) '#' else '.' })
        }
    }
}

/**
 * Draws [imageVector], or its HD twin where that is not smaller (HD spec H2 ruling 1), at the largest whole-number multiple
 * of the drawn art's grid (its viewport width, in physical pixels) that fits [targetDp], centred. Pass [tint] to recolour
 * single-colour art.
 */
@Composable
fun PixelImage(
    imageVector: ImageVector,
    targetDp: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val density = LocalDensity.current
    val art = HdTwins.pick(imageVector, targetDp.value, density.density, nearest = false)
    val artPx = art.viewportWidth.toInt()
    val k = PixelArt.integerScale(artPx, targetDp.value, density.density)
    val side = with(density) { (k * artPx).toDp() }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(
            painter = rememberVectorPainter(art),
            contentDescription = contentDescription,
            modifier = Modifier.requiredSize(side),
            colorFilter = tint?.let { ColorFilter.tint(it) },
        )
    }
}
