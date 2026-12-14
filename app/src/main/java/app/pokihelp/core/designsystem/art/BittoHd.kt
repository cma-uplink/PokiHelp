package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Bitto on a 48x48 grid (HD spec H2): a twin of each [Bitto] frame in Bitto's palette. [BittoPose.art] stays the 24-grid
 * frame; [HdTwins] swaps the twin in where it draws at least as big (spec ruling 1). The launcher icon and splash are
 * generated from [idleRows].
 */
internal object BittoHd {
    const val SIZE = 48

    private class Canvas {
        val g = Array(SIZE) { CharArray(SIZE) { '.' } }
        fun px(x: Int, y: Int, c: Char) { g[y][x] = c }
        fun rect(x0: Int, y0: Int, x1: Int, y1: Int, c: Char) {
            for (y in y0..y1) for (x in x0..x1) g[y][x] = c
        }
        fun pxs(c: Char, vararg p: Pair<Int, Int>) = p.forEach { px(it.first, it.second, c) }

        /** Antenna spark: a 4-wide diamond in [c] (cyan, or red on the error pose). */
        fun spark(c: Char) { rect(23, 1, 24, 1, c); rect(22, 2, 25, 2, c); rect(23, 3, 24, 3, c) }
        fun capsule(x0: Int, y0: Int, x1: Int, y1: Int) { rect(x0, y0, x1, y1, 'e'); pxs('n', x0 to y0, x1 to y0, x0 to y1, x1 to y1) }
        fun eyes() { capsule(18, 24, 21, 29); capsule(28, 24, 31, 29) }
        fun clearEyes() = rect(14, 22, 35, 35, 'n')
        fun rows() = g.map { String(it) }
    }

    /** Plan ruling 8: 1px ink outline, light top and left edge, 2px shade bottom and right; features at today's places doubled. */
    private fun base() = Canvas().apply {
        spark('c'); rect(23, 4, 24, 9, 's')
        rect(6, 10, 41, 41, 'o'); rect(7, 11, 40, 40, 'b')
        rect(7, 11, 40, 11, 'h'); rect(7, 11, 7, 39, 'h')
        rect(8, 39, 40, 40, 's'); rect(39, 12, 40, 40, 's')
        for (x in intArrayOf(13, 16, 19, 22)) rect(x, 13, x, 15, 's')
        rect(12, 18, 35, 19, 'g'); rect(12, 18, 13, 35, 'g'); rect(14, 20, 35, 35, 'n'); px(15, 21, 'h')
        rect(11, 42, 20, 47, 'o'); rect(12, 42, 19, 46, 's'); rect(27, 42, 36, 47, 'o'); rect(28, 42, 35, 46, 's')
        rect(1, 23, 5, 26, 'o'); rect(2, 24, 5, 25, 's'); rect(42, 23, 46, 26, 'o'); rect(42, 24, 45, 25, 's')
        eyes()
    }

    private fun make(name: String, f: Canvas.() -> Unit): ImageVector =
        PixelArt.grid("bitto_hd_$name", base().apply(f).rows(), Bitto.palette)

    /** The HD idle grid, row by row ('.' clear): the one source of the launcher icon and splash. */
    val idleRows: List<String> by lazy { base().rows() }

    val idle: ImageVector by lazy { PixelArt.grid("bitto_hd_idle", idleRows, Bitto.palette) }

    /** Lids: a 4x2 bar across the middle of each eye. */
    val idleBlink: ImageVector by lazy { make("idle_blink") { clearEyes(); rect(18, 26, 21, 27, 'e'); rect(28, 26, 31, 27, 'e') } }

    /** Each 24-grid frame with its 48-grid twin. Task 7 adds the other eleven; a pose and its blink always come together. */
    val twins: List<Pair<ImageVector, ImageVector>> by lazy { listOf(Bitto.idle to idle, Bitto.idleBlink to idleBlink) }
}
