package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Bitto the cartridge mascot, 24x24 px, multi-colour. */
object Bitto {
    internal val palette = mapOf(
        'o' to Color(0xFF1C1428), // ink outline
        'b' to Color(0xFF7B6CF6), // body
        's' to Color(0xFF5A4BD1), // shade
        'h' to Color(0xFFA99FFF), // highlight
        'g' to Color(0xFFFFC83D), // gold label edge
        'n' to Color(0xFF2A2F5C), // screen face
        'e' to Color(0xFFFFF9EC), // eyes
        'p' to Color(0xFFFF86B0), // cheeks
        'c' to Color(0xFF6EDAFF), // antenna spark
        'r' to Color(0xFFFF5A5F), // error red
        'l' to Color(0xFF4CC764), // confetti green
    )

    private class Canvas {
        val g = Array(24) { CharArray(24) { '.' } }
        fun px(x: Int, y: Int, c: Char) { g[y][x] = c }
        fun rect(x0: Int, y0: Int, x1: Int, y1: Int, c: Char) {
            for (y in y0..y1) for (x in x0..x1) g[y][x] = c
        }
        fun pxs(c: Char, vararg p: Pair<Int, Int>) = p.forEach { px(it.first, it.second, c) }
        fun clearEyes() = rect(7, 11, 17, 17, 'n')
        fun clearArms() { rect(0, 7, 2, 13, '.'); rect(21, 7, 23, 13, '.') }
        fun rows() = g.map { String(it) }
    }

    private fun base() = Canvas().apply {
        rect(11, 1, 12, 1, 'c'); rect(11, 2, 12, 4, 's')
        rect(3, 5, 20, 20, 'o'); rect(4, 6, 19, 19, 'b'); rect(4, 6, 19, 6, 'h')
        for (x in intArrayOf(7, 9, 11)) px(x, 7, 's')
        rect(4, 19, 19, 19, 's'); rect(19, 7, 19, 19, 's')
        rect(6, 9, 17, 9, 'g'); rect(6, 9, 6, 17, 'g'); rect(7, 10, 17, 17, 'n')
        rect(6, 21, 9, 22, 's'); rect(14, 21, 17, 22, 's')
        rect(6, 23, 9, 23, 'o'); rect(14, 23, 17, 23, 'o')
        rect(1, 12, 2, 12, 's'); rect(21, 12, 22, 12, 's')
        rect(9, 12, 10, 14, 'e'); rect(14, 12, 15, 14, 'e')
    }

    private fun Canvas.happyFace() {
        clearEyes()
        pxs('e', 8 to 14, 9 to 13, 10 to 14, 14 to 14, 15 to 13, 16 to 14)
        rect(8, 16, 9, 16, 'p'); rect(15, 16, 16, 16, 'p'); rect(11, 16, 13, 16, 'e')
    }

    private fun make(name: String, f: Canvas.() -> Unit): ImageVector =
        PixelArt.grid("bitto_$name", base().apply(f).rows(), palette)

    /** The idle grid, row by row ('.' clear): the in-app sprite and the one source of the launcher icon and splash. */
    internal val idleRows: List<String> by lazy { base().rows() }

    val idle: ImageVector by lazy { PixelArt.grid("bitto_idle", idleRows, palette) }

    val idleBlink: ImageVector by lazy {
        make("idle_blink") { clearEyes(); rect(9, 13, 10, 13, 'e'); rect(14, 13, 15, 13, 'e') }
    }

    val happy: ImageVector by lazy {
        make("happy") { happyFace(); pxs('s', 0 to 11, 23 to 11) }
    }

    private fun Canvas.thoughtDots() { rect(19, 0, 21, 0, 'g'); pxs('g', 21 to 1, 20 to 2, 20 to 4) }

    val thinking: ImageVector by lazy {
        make("thinking") { clearEyes(); rect(10, 11, 11, 13, 'e'); rect(15, 11, 16, 13, 'e'); rect(11, 16, 12, 16, 'e'); thoughtDots() }
    }

    /** Thinking with the eyes shut to their middle row: the blink frame. */
    val thinkingBlink: ImageVector by lazy {
        make("thinking_blink") { clearEyes(); rect(10, 12, 11, 12, 'e'); rect(15, 12, 16, 12, 'e'); rect(11, 16, 12, 16, 'e'); thoughtDots() }
    }

    val sleeping: ImageVector by lazy {
        make("sleeping") {
            clearEyes(); rect(8, 13, 10, 13, 'e'); rect(14, 13, 16, 13, 'e')
            rect(11, 1, 12, 1, '.')
            rect(18, 0, 21, 0, 'c'); pxs('c', 20 to 1, 19 to 2); rect(18, 3, 21, 3, 'c')
        }
    }

    val error: ImageVector by lazy {
        make("error") {
            clearEyes(); rect(11, 1, 12, 1, 'r')
            pxs('r', 8 to 12, 10 to 12, 9 to 13, 8 to 14, 10 to 14, 14 to 12, 16 to 12, 15 to 13, 14 to 14, 16 to 14)
            pxs('e', 10 to 16, 11 to 17, 12 to 16, 13 to 17, 14 to 16)
        }
    }

    val celebrating: ImageVector by lazy {
        make("celebrating") {
            clearArms(); happyFace()
            pxs('s', 2 to 11, 1 to 10, 0 to 9, 21 to 11, 22 to 10, 23 to 9)
            pxs('g', 1 to 3, 21 to 4); pxs('p', 4 to 1, 23 to 6); pxs('l', 20 to 1, 0 to 5); pxs('c', 7 to 0, 22 to 2)
        }
    }

    private fun Canvas.magnifierUp() {
        pxs('s', 22 to 11)
        rect(19, 0, 23, 4, 'o'); pxs('.', 19 to 0, 23 to 0, 19 to 4, 23 to 4); rect(20, 1, 22, 3, 'c'); px(20, 1, 'e')
        rect(23, 5, 23, 9, 'g'); px(22, 10, 'g')
    }

    /** Eyes glance right; right arm up holding a magnifier (ink ring, cyan lens, gold handle). */
    val searching: ImageVector by lazy {
        make("searching") { clearEyes(); rect(11, 12, 12, 14, 'e'); rect(15, 12, 16, 14, 'e'); magnifierUp() }
    }

    /** Searching with the eyes shut to their middle row: the blink frame. */
    val searchingBlink: ImageVector by lazy {
        make("searching_blink") { clearEyes(); rect(11, 13, 12, 13, 'e'); rect(15, 13, 16, 13, 'e'); magnifierUp() }
    }

    /** Flat eyes, a small frown, arms lowered, an empty magnifier by the feet. */
    val noResults: ImageVector by lazy {
        make("no_results") {
            clearEyes(); rect(9, 13, 10, 13, 'e'); rect(14, 13, 15, 13, 'e'); pxs('e', 10 to 17, 11 to 16, 12 to 16, 13 to 16, 14 to 17)
            clearArms(); pxs('s', 2 to 13, 1 to 14, 21 to 13, 22 to 14)
            rect(0, 15, 4, 19, 'o'); pxs('.', 0 to 15, 4 to 15, 0 to 19); rect(1, 16, 3, 18, 'c'); px(1, 16, 'e')
            pxs('g', 1 to 19, 1 to 20, 0 to 21, 0 to 22)
        }
    }

    /** Antenna spark off, dim eyes, flat mouth, a cream cloud crossed by a red slash. */
    val offline: ImageVector by lazy {
        make("offline") {
            rect(11, 1, 12, 1, '.'); rect(11, 2, 12, 2, 'o')
            clearEyes(); rect(9, 13, 10, 14, 'e'); rect(14, 13, 15, 14, 'e'); rect(11, 16, 13, 16, 'e')
            rect(15, 0, 16, 0, 'o'); rect(19, 0, 21, 0, 'o'); pxs('o', 14 to 1, 17 to 1, 18 to 1, 22 to 1, 13 to 2, 23 to 2, 13 to 3, 23 to 3); rect(14, 4, 22, 4, 'o')
            rect(15, 1, 16, 1, 'e'); rect(19, 1, 21, 1, 'e'); rect(14, 2, 22, 3, 'e')
            pxs('r', 16 to 4, 17 to 3, 18 to 2, 19 to 1, 20 to 0)
        }
    }

    /** Happy face, right arm out offering a red-and-cream ball. */
    val noTeams: ImageVector by lazy {
        make("no_teams") {
            happyFace()
            px(21, 13, 's')
            rect(18, 14, 22, 18, 'o'); pxs('.', 18 to 14, 22 to 14, 18 to 18, 22 to 18)
            rect(19, 15, 21, 15, 'r'); rect(19, 17, 21, 17, 'e'); rect(19, 16, 21, 16, 'o'); px(20, 16, 'e')
        }
    }

    val all: List<ImageVector> by lazy {
        listOf(idle, happy, thinking, sleeping, error, celebrating, searching, noResults, offline, noTeams)
    }
}

/** Mascot poses, each mapped to its [Bitto] vector. */
enum class BittoPose { Idle, Happy, Thinking, Sleeping, Error, Celebrating, Searching, NoResults, Offline, NoTeams }

val BittoPose.art: ImageVector
    get() = when (this) {
        BittoPose.Idle -> Bitto.idle
        BittoPose.Happy -> Bitto.happy
        BittoPose.Thinking -> Bitto.thinking
        BittoPose.Sleeping -> Bitto.sleeping
        BittoPose.Error -> Bitto.error
        BittoPose.Celebrating -> Bitto.celebrating
        BittoPose.Searching -> Bitto.searching
        BittoPose.NoResults -> Bitto.noResults
        BittoPose.Offline -> Bitto.offline
        BittoPose.NoTeams -> Bitto.noTeams
    }

/**
 * The 120ms blink frame for poses drawn with open eyes; null for the rest. Happy and NoTeams already have arched eyes and
 * NoResults flat ones, so a blink would be the same picture; Sleeping, Error, Celebrating and Offline never blink.
 */
val BittoPose.blinkArt: ImageVector?
    get() = when (this) {
        BittoPose.Idle -> Bitto.idleBlink
        BittoPose.Thinking -> Bitto.thinkingBlink
        BittoPose.Searching -> Bitto.searchingBlink
        else -> null
    }
