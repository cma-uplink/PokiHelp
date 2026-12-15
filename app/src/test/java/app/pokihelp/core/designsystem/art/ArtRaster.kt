package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** ARGB pixels, row by row; 0 is clear. Test-only. */
internal typealias Pixels = Array<IntArray>

/** Reads a [PixelArt.grid] vector (one 1-px-tall rect per run: MoveTo, then a positive relative H) back to its pixels. */
internal fun ImageVector.pixels(): Pixels {
    val out = Array(viewportHeight.toInt()) { IntArray(viewportWidth.toInt()) }
    for (p in root.filterIsInstance<VectorPath>()) {
        val argb = (p.fill as SolidColor).value.toArgb()
        var x = 0
        var y = 0
        for (n in p.pathData) when (n) {
            is PathNode.MoveTo -> { x = n.x.toInt(); y = n.y.toInt() }
            is PathNode.RelativeHorizontalTo -> {
                val dx = n.dx.toInt()
                if (dx > 0) for (i in x until x + dx) out[y][i] = argb
                x += dx
            }
            else -> Unit
        }
    }
    return out
}

internal fun charGrid(rows: List<String>, palette: Map<Char, Int>): Pixels =
    Array(rows.size) { y -> IntArray(rows[0].length) { x -> palette[rows[y][x]] ?: 0 } }

internal fun Pixels.colours(): Set<Int> = flatMap { row -> row.filter { it != 0 } }.toSet()

internal fun Pixels.opaqueCount(): Int = sumOf { row -> row.count { it != 0 } }

/** [minX, minY, maxX, maxY] of the opaque pixels, or null when there are none. */
internal fun Pixels.bounds(): IntArray? {
    var minX = Int.MAX_VALUE; var minY = Int.MAX_VALUE; var maxX = -1; var maxY = -1
    forEachIndexed { y, row ->
        row.forEachIndexed { x, c ->
            if (c != 0) { minX = minOf(minX, x); minY = minOf(minY, y); maxX = maxOf(maxX, x); maxY = maxOf(maxY, y) }
        }
    }
    return if (maxX < 0) null else intArrayOf(minX, minY, maxX, maxY)
}

internal fun Pixels.crop(): Pixels {
    val b = requireNotNull(bounds()) { "nothing to crop" }
    return Array(b[3] - b[1] + 1) { y -> IntArray(b[2] - b[0] + 1) { x -> this[b[1] + y][b[0] + x] } }
}

internal fun Pixels.mirrorX(): Pixels = Array(size) { y -> this[y].reversedArray() }
internal fun Pixels.flipY(): Pixels = Array(size) { y -> this[size - 1 - y].copyOf() }
internal fun Pixels.transposed(): Pixels = Array(this[0].size) { x -> IntArray(size) { y -> this[y][x] } }
internal fun Pixels.sameAs(o: Pixels): Boolean = size == o.size && indices.all { this[it].contentEquals(o[it]) }

/** True when every 2x2 block on even coordinates is one colour (or clear): a plain 2x upscale of a coarser grid. */
internal fun Pixels.isPlainUpscale(): Boolean =
    (0 until size / 2).all { by ->
        (0 until this[0].size / 2).all { bx ->
            val c = this[2 * by][2 * bx]
            this[2 * by][2 * bx + 1] == c && this[2 * by + 1][2 * bx] == c && this[2 * by + 1][2 * bx + 1] == c
        }
    }

/** Opaque pixels other than [ink] that touch a clear pixel or the edge side-on: none for an ink-outlined glyph. */
internal fun Pixels.unoutlined(ink: Int): List<Pair<Int, Int>> {
    fun clear(x: Int, y: Int) = y !in indices || x !in this[0].indices || this[y][x] == 0
    return indices.flatMap { y ->
        this[y].indices.filter { x ->
            this[y][x] != 0 && this[y][x] != ink && (clear(x - 1, y) || clear(x + 1, y) || clear(x, y - 1) || clear(x, y + 1))
        }.map { x -> x to y }
    }
}

/** Opaque pixels in no fully opaque 2x2 block: parts of lines thinner than 2 art px. */
internal fun Pixels.hairlines(): List<Pair<Int, Int>> {
    fun on(x: Int, y: Int) = y in indices && x in this[0].indices && this[y][x] != 0
    fun block(x: Int, y: Int) = on(x, y) && on(x + 1, y) && on(x, y + 1) && on(x + 1, y + 1)
    return indices.flatMap { y ->
        this[y].indices.filter { x -> on(x, y) && !block(x, y) && !block(x - 1, y) && !block(x, y - 1) && !block(x - 1, y - 1) }
            .map { x -> x to y }
    }
}

internal fun Pixels.tinted(argb: Int): Pixels = Array(size) { y -> IntArray(this[y].size) { x -> if (this[y][x] != 0) argb else 0 } }

/** Each pixel's channels times [argb]'s, as BlendMode.Modulate tints the shaded arrows. */
internal fun Pixels.multiplied(argb: Int): Pixels = Array(size) { y ->
    IntArray(this[y].size) { x ->
        val c = this[y][x]
        if (c == 0) 0 else (0..3).fold(0) { acc, i -> val s = 8 * i; acc or (((c ushr s and 255) * (argb ushr s and 255) / 255) shl s) }
    }
}

internal fun Pixels.scaled(k: Int): Pixels = Array(size * k) { y -> IntArray(this[0].size * k) { x -> this[y / k][x / k] } }

/** [a] then [b] to its right, top-aligned, [gap] clear pixels apart. */
internal fun sideBySide(a: Pixels, b: Pixels, gap: Int = 4): Pixels =
    Array(maxOf(a.size, b.size)) { y ->
        IntArray(a[0].size + gap + b[0].size) { x ->
            when {
                x < a[0].size -> if (y < a.size) a[y][x] else 0
                x >= a[0].size + gap -> if (y < b.size) b[y][x - a[0].size - gap] else 0
                else -> 0
            }
        }
    }

/** Preview sheets for the controller's eyes, under app/build/art-preview (rewritten by every run). */
internal object ArtPreview {
    val dir = File("build/art-preview")

    /** Draws [cells] (already scaled) in rows of [columns] on [bg], each with its name under it. */
    fun sheet(file: String, cells: List<Pair<String, Pixels>>, bg: Int, columns: Int = 8): File {
        val cw = maxOf(cells.maxOf { it.second[0].size }, 96) + 8
        val ch = cells.maxOf { it.second.size } + 24
        val cols = minOf(columns, cells.size)
        val img = BufferedImage(cw * cols, ch * ((cells.size + cols - 1) / cols), BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.color = java.awt.Color(bg, true)
        g.fillRect(0, 0, img.width, img.height)
        val light = ((bg shr 16 and 255) + (bg shr 8 and 255) + (bg and 255)) > 384
        g.color = if (light) java.awt.Color.BLACK else java.awt.Color.WHITE
        cells.forEachIndexed { i, (name, px) ->
            val ox = (i % cols) * cw + 4
            val oy = (i / cols) * ch + 4
            px.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c != 0) img.setRGB(ox + x, oy + y, c) } }
            g.drawString(name, ox, oy + px.size + 16)
        }
        g.dispose()
        dir.mkdirs()
        return File(dir, file).also { ImageIO.write(img, "png", it) }
    }
}
