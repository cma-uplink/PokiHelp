package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.max

/** Isometric (2:1) prisms rasterised to a square pixel grid: the nav's voxel icons (spec §2.3). */
object VoxelArt {
    /** Box at ([x], [y], [z]) with size [w]×[d]×[h] voxel units; [left] is the +y face, [right] the +x face. */
    data class Prism(val x: Float, val y: Float, val z: Float, val w: Float, val d: Float, val h: Float, val top: Color, val left: Color, val right: Color)

    private class Pt(val x: Float, val y: Float)
    private fun p(x: Float, y: Float, z: Float) = Pt(x - y, (x + y) / 2f - z)

    private fun faces(q: Prism): List<Pair<List<Pt>, Color>> = with(q) {
        val t = listOf(p(x, y, z + h), p(x + w, y, z + h), p(x + w, y + d, z + h), p(x, y + d, z + h))
        val l = listOf(p(x, y + d, z + h), p(x + w, y + d, z + h), p(x + w, y + d, z), p(x, y + d, z))
        val r = listOf(p(x + w, y, z + h), p(x + w, y + d, z + h), p(x + w, y + d, z), p(x + w, y, z))
        listOf(l to left, r to right, t to top)
    }

    private fun inside(poly: List<Pt>, px: Float, py: Float): Boolean {
        var sign = 0
        for (i in poly.indices) {
            val a = poly[i]; val b = poly[(i + 1) % poly.size]
            val cross = (b.x - a.x) * (py - a.y) - (b.y - a.y) * (px - a.x)
            if (cross != 0f) { val s = if (cross > 0) 1 else -1; if (sign == 0) sign = s else if (s != sign) return false }
        }
        return true
    }

    /** Grid rows of colours (null = empty). Painter's order by x+y+z; 1px [ink] outline around the silhouette; 1px margin kept for it. */
    fun rasterize(prisms: List<Prism>, size: Int, ink: Color): List<List<Color?>> {
        val polys = prisms.sortedBy { it.x + it.y + it.z }.flatMap(::faces)
        val pts = polys.flatMap { it.first }
        val minX = pts.minOf { it.x }; val maxX = pts.maxOf { it.x }; val minY = pts.minOf { it.y }; val maxY = pts.maxOf { it.y }
        val span = max(maxX - minX, maxY - minY)
        val scale = (size - 2) / span
        val ox = (size - (maxX - minX) * scale) / 2f; val oy = (size - (maxY - minY) * scale) / 2f
        val grid = MutableList(size) { MutableList<Color?>(size) { null } }
        for (row in 0 until size) for (col in 0 until size) {
            val wx = minX + (col + 0.5f - ox) / scale; val wy = minY + (row + 0.5f - oy) / scale
            for ((poly, c) in polys) if (inside(poly, wx, wy)) grid[row][col] = c
        }
        val filled = grid.map { it.toList() }
        for (row in 0 until size) for (col in 0 until size) if (filled[row][col] == null) {
            val touches = listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0).any { (dx, dy) -> filled.getOrNull(row + dy)?.getOrNull(col + dx) != null }
            if (touches) grid[row][col] = ink
        }
        return grid
    }

    private val bottomGaps = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** Empty pixel rows under the art of the icon built with [name], so callers can stand it on a surface. */
    fun bottomGap(name: String): Int = bottomGaps[name] ?: 0

    fun icon(name: String, prisms: List<Prism>, size: Int, ink: Color): ImageVector {
        val g = rasterize(prisms, size, ink)
        bottomGaps[name] = g.takeLastWhile { row -> row.all { it == null } }.size
        return fromColours(name, g)
    }

    /** A grid of colours (null = clear) as a [PixelArt.grid] vector. */
    internal fun fromColours(name: String, g: List<List<Color?>>): ImageVector {
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val palette = g.flatten().filterNotNull().distinct().mapIndexed { i, c -> chars[i] to c }.toMap()
        val byColor = palette.entries.associate { (k, v) -> v to k }
        val rows = g.map { r -> r.joinToString("") { c -> c?.let { byColor.getValue(it).toString() } ?: "." } }
        return PixelArt.grid(name, rows, palette)
    }
}
