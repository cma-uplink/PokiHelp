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
        fun clearArms() { rect(0, 14, 5, 27, '.'); rect(42, 14, 47, 27, '.') }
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

    /** Both arm stubs with their outline, top row [y] (idle's are at 23). */
    private fun Canvas.arms(y: Int) {
        clearArms(); rect(1, y, 5, y + 3, 'o'); rect(2, y + 1, 5, y + 2, 's'); rect(42, y, 46, y + 3, 'o'); rect(42, y + 1, 45, y + 2, 's')
    }

    /** A round 10x10 [fill] disc in a 1px ink ring, top left at ([x], [y]): the magnifier lens and the ball. */
    private fun Canvas.disc(x: Int, y: Int, fill: Char) {
        rect(x + 3, y, x + 6, y + 9, 'o'); rect(x + 1, y + 1, x + 8, y + 8, 'o'); rect(x, y + 3, x + 9, y + 6, 'o')
        rect(x + 3, y + 1, x + 6, y + 8, fill); rect(x + 2, y + 2, x + 7, y + 7, fill); rect(x + 1, y + 3, x + 8, y + 6, fill)
    }

    /** The magnifier's cyan lens with its glint at the top left. */
    private fun Canvas.lens(x: Int, y: Int) { disc(x, y, 'c'); rect(x + 2, y + 2, x + 3, y + 3, 'e') }

    /** Arched eyes, pink cheeks and a smile. */
    private fun Canvas.happyFace() {
        clearEyes()
        for (x0 in intArrayOf(16, 28)) {
            rect(x0 + 2, 26, x0 + 3, 26, 'e'); pxs('e', x0 + 1 to 27, x0 + 4 to 27, x0 to 28, x0 + 5 to 28)
        }
        rect(16, 31, 18, 32, 'p'); rect(31, 31, 33, 32, 'p')
        pxs('e', 22 to 31, 27 to 31); rect(23, 32, 26, 32, 'e')
    }

    /** Three gold dots growing toward the top right. */
    private fun Canvas.thoughtDots() { px(31, 8, 'g'); rect(34, 5, 35, 6, 'g'); rect(38, 1, 40, 3, 'g') }

    /** Right arm raised, its fist on the gold handle of a magnifier held above the head. */
    private fun Canvas.magnifierUp() {
        rect(42, 14, 47, 27, '.')
        pxs('s', 44 to 20, 45 to 20, 43 to 21, 44 to 21, 45 to 21, 42 to 22, 43 to 22, 44 to 22, 42 to 23, 43 to 23)
        pxs('o', 43 to 20, 46 to 20, 42 to 21, 46 to 21, 45 to 22, 44 to 23, 42 to 24, 43 to 24)
        lens(36, 0)
        rect(44, 9, 45, 19, 'g'); rect(43, 9, 43, 19, 'o'); rect(46, 9, 46, 19, 'o'); px(45, 8, 'o')
    }

    val happy: ImageVector by lazy { make("happy") { happyFace(); arms(21) } }

    /** Eyes up and right toward the dots, mouth to one side. */
    val thinking: ImageVector by lazy {
        make("thinking") { clearEyes(); capsule(20, 22, 23, 27); capsule(30, 22, 33, 27); rect(22, 32, 23, 32, 'e'); thoughtDots() }
    }

    /** Thinking with the eyes shut to their middle two rows: the blink frame. */
    val thinkingBlink: ImageVector by lazy {
        make("thinking_blink") { clearEyes(); rect(20, 24, 23, 25, 'e'); rect(30, 24, 33, 25, 'e'); rect(22, 32, 23, 32, 'e'); thoughtDots() }
    }

    /** Closed lids, the spark off, "z z Z" drifting up to the right. */
    val sleeping: ImageVector by lazy {
        make("sleeping") {
            clearEyes()
            for (x0 in intArrayOf(16, 28)) { pxs('e', x0 to 27, x0 + 5 to 27); rect(x0 + 1, 28, x0 + 4, 28, 'e') }
            rect(22, 1, 25, 3, '.')
            rect(30, 7, 32, 7, 'c'); px(31, 8, 'c'); rect(30, 9, 32, 9, 'c')
            rect(35, 3, 38, 3, 'c'); pxs('c', 37 to 4, 36 to 5); rect(35, 6, 38, 6, 'c')
            rect(42, 0, 46, 0, 'c'); pxs('c', 45 to 1, 44 to 2, 43 to 3); rect(42, 4, 46, 4, 'c')
        }
    }

    /** Red X eyes, a wavy mouth, the red spark. */
    val error: ImageVector by lazy {
        make("error") {
            clearEyes(); spark('r')
            for (x0 in intArrayOf(17, 28)) for (i in 0..4) pxs('r', x0 + i to 24 + i, x0 + 4 - i to 24 + i)
            pxs('e', 20 to 32, 21 to 31, 22 to 31, 23 to 32, 24 to 33, 25 to 33, 26 to 32, 27 to 31, 28 to 31, 29 to 32)
        }
    }

    /** Both arms up, a happy face, confetti around the head. */
    val celebrating: ImageVector by lazy {
        make("celebrating") {
            clearArms(); happyFace()
            val fill = arrayOf(1 to 20, 2 to 20, 1 to 21, 2 to 21, 3 to 21, 2 to 22, 3 to 22, 4 to 22, 3 to 23, 4 to 23, 5 to 23, 4 to 24, 5 to 24)
            val ink = arrayOf(1 to 19, 2 to 19, 0 to 20, 3 to 20, 0 to 21, 4 to 21, 1 to 22, 5 to 22, 2 to 23, 3 to 24, 4 to 25, 5 to 25)
            for ((c, p) in listOf('s' to fill, 'o' to ink)) { pxs(c, *p); pxs(c, *p.map { 47 - it.first to it.second }.toTypedArray()) }
            rect(2, 6, 3, 7, 'g'); rect(42, 8, 44, 8, 'g')
            rect(8, 2, 9, 3, 'p'); rect(46, 12, 46, 14, 'p')
            rect(40, 2, 41, 3, 'l'); rect(0, 10, 0, 12, 'l')
            rect(14, 0, 16, 0, 'c'); rect(44, 4, 45, 5, 'c')
        }
    }

    /** Eyes glance right; right arm up holding a magnifier. */
    val searching: ImageVector by lazy {
        make("searching") { clearEyes(); capsule(22, 24, 25, 29); capsule(30, 24, 33, 29); magnifierUp() }
    }

    /** Searching with the eyes shut: the blink frame. */
    val searchingBlink: ImageVector by lazy {
        make("searching_blink") { clearEyes(); rect(22, 26, 25, 27, 'e'); rect(30, 26, 33, 27, 'e'); magnifierUp() }
    }

    /** Flat lids, a small frown, arms lowered, an empty magnifier leaning by the left foot. */
    val noResults: ImageVector by lazy {
        make("no_results") {
            clearEyes(); rect(18, 27, 21, 27, 'e'); rect(28, 27, 31, 27, 'e'); rect(23, 32, 26, 32, 'e'); pxs('e', 22 to 33, 27 to 33)
            arms(25)
            lens(0, 30)
            rect(3, 40, 4, 41, 'g'); rect(2, 42, 3, 43, 'g'); rect(1, 44, 2, 46, 'g')
            pxs('o', 2 to 40, 2 to 41, 1 to 42, 1 to 43, 5 to 40, 5 to 41, 4 to 42, 4 to 43, 3 to 44, 3 to 45, 3 to 46)
            rect(0, 44, 0, 46, 'o'); rect(1, 47, 2, 47, 'o')
        }
    }

    /** Spark off with an ink stem top, dim half-open eyes, a flat mouth, a cream cloud crossed by a red slash. */
    val offline: ImageVector by lazy {
        make("offline") {
            rect(22, 1, 25, 3, '.'); rect(23, 4, 24, 4, 'o')
            clearEyes(); capsule(18, 27, 21, 29); capsule(28, 27, 31, 29); rect(23, 32, 26, 32, 'e')
            rect(37, 0, 41, 0, 'o'); rect(36, 1, 42, 1, 'o'); rect(30, 2, 43, 2, 'o')
            rect(29, 3, 44, 3, 'o'); rect(28, 4, 45, 4, 'o'); rect(27, 5, 46, 7, 'o'); rect(28, 8, 45, 8, 'o'); rect(29, 9, 44, 9, 'o')
            rect(37, 1, 41, 1, 'e'); rect(36, 2, 42, 2, 'e'); rect(30, 3, 43, 3, 'e'); rect(29, 4, 44, 4, 'e')
            rect(28, 5, 45, 7, 'e'); rect(29, 8, 44, 8, 'e')
            for (i in 0..9) rect(32 + i, 9 - i, 33 + i, 9 - i, 'r')
        }
    }

    /** Happy face, right arm out holding a red-and-cream ball in front of the body. */
    val noTeams: ImageVector by lazy {
        make("no_teams") {
            happyFace()
            rect(42, 26, 43, 27, 's'); pxs('o', 44 to 27, 43 to 28)
            disc(36, 28, 'e')
            rect(39, 29, 42, 29, 'r'); rect(38, 30, 43, 30, 'r'); rect(37, 31, 44, 31, 'r')
            rect(37, 32, 44, 33, 'o'); rect(40, 32, 41, 33, 'e')
        }
    }

    /** Each 24-grid frame with its 48-grid twin: all 13 (spec ruling 1). */
    val twins: List<Pair<ImageVector, ImageVector>> by lazy {
        listOf(
            Bitto.idle to idle, Bitto.idleBlink to idleBlink, Bitto.happy to happy, Bitto.thinking to thinking,
            Bitto.thinkingBlink to thinkingBlink, Bitto.sleeping to sleeping, Bitto.error to error,
            Bitto.celebrating to celebrating, Bitto.searching to searching, Bitto.searchingBlink to searchingBlink,
            Bitto.noResults to noResults, Bitto.offline to offline, Bitto.noTeams to noTeams,
        )
    }
}
