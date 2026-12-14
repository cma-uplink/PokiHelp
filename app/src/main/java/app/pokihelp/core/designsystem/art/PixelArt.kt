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
import kotlin.math.floor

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

    /** Single-colour icon: black so callers tint it. Art is centred on a 16x16 grid. */
    fun icon(name: String, rows: List<String>): ImageVector =
        grid(name, centered(rows, 16), mapOf('#' to Color.Black))

    /** Integer scale k = max(1, floor(targetDp * density / artPx)). */
    fun integerScale(artPx: Int, targetDp: Float, density: Float): Int =
        maxOf(1, floor(targetDp * density / artPx + 1e-4f).toInt())

    /** Nearest whole scale k = max(1, round(targetDp * density / artPx)): for glyphs that keep their layout size and may overhang into their own margin. */
    fun nearestScale(artPx: Int, targetDp: Float, density: Float): Int =
        maxOf(1, kotlin.math.round(targetDp * density / artPx).toInt())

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

    internal fun outlineShape(w: Int, h: Int, f: (Int, Int) -> Boolean): List<String> =
        shape(w, h) { x, y ->
            fun on(a: Int, b: Int) = a in 0 until w && b in 0 until h && f(a, b)
            on(x, y) && !(on(x - 1, y) && on(x + 1, y) && on(x, y - 1) && on(x, y + 1))
        }

    internal fun transpose(rows: List<String>): List<String> =
        List(rows[0].length) { x -> String(CharArray(rows.size) { y -> rows[y][x] }) }
}

/**
 * Draws [imageVector] at a whole-number multiple of [artPx] physical pixels, centred in [targetDp].
 * Pass [tint] to recolour single-colour art.
 */
@Composable
fun PixelImage(
    imageVector: ImageVector,
    artPx: Int,
    targetDp: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val density = LocalDensity.current
    val k = PixelArt.integerScale(artPx, targetDp.value, density.density)
    val side = with(density) { (k * artPx).toDp() }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(
            painter = rememberVectorPainter(imageVector),
            contentDescription = contentDescription,
            modifier = Modifier.requiredSize(side),
            colorFilter = tint?.let { ColorFilter.tint(it) },
        )
    }
}
