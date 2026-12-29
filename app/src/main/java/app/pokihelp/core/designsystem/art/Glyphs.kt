package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** One flat glyph in one colour, cut to its drawing: [rows] of '#' and '.', each cell 1dp at its own size. */
class Glyph internal constructor(val name: String, internal val rows: List<String>) {
    val width: Int get() = rows[0].length
    val height: Int get() = rows.size

    /** The same drawing in the middle of the 16 grid, for the places that take an [ImageVector] (a button's icon). */
    val icon: ImageVector by lazy { PixelArt.icon("glyph-$name", rows, maxOf(16, width, height)) }
}

/**
 * The small one-colour glyphs of the 0.51 design that stand inside controls and lines of text. They have no margin of their own,
 * so the gaps beside them are the design's gaps. Glyphs that stand alone in a 48dp target (Back, Search, Close, More, the bell,
 * Expand) are [PixelIcons]; coloured pictures are [WardekoIcons].
 */
object Glyphs {
    private fun g(name: String, vararg rows: String) = Glyph(name, rows.toList())

    /** The flat tick: switch thumb, checkbox, a good status. */
    val check by lazy {
        g(
            "check",
            "..........##", ".........###", "........###.", "##.....###..", "###...###...", ".###.###....", "..#####.....",
            "...###......", "....#.......",
        )
    }

    /** Watch: a bold "!" (bar, gap, dot). */
    val watch by lazy {
        g(
            "watch",
            "####", "####", "####", "####", ".##.", ".##.", "....", ".##.", ".##.",
        )
    }

    /** Problem: a flat triangle. */
    val problem by lazy {
        g(
            "problem",
            ".......#........", "......###.......", "......####......", ".....#####......", "....#######.....",
            "....########....", "...#########....", "...##########...", "..###########...", "..############..",
            ".#############..", ".##############.", "###############.", ".###############", ".###############",
            "..#############.",
        )
    }

    /** A small cross: clear a field, remove a chip. */
    val clear by lazy {
        g(
            "clear",
            "##....##", "###..###", ".######.", "..####..", "..####..", ".######.", "###..###", "##....##",
        )
    }

    /** Plus in one colour, for steppers. */
    val plus by lazy {
        g(
            "plus",
            ".....##.....", ".....##.....", ".....##.....", ".....##.....", ".....##.....", "############", "############",
            ".....##.....", ".....##.....", ".....##.....", ".....##.....", ".....##.....",
        )
    }

    /** Minus in one colour, for steppers. */
    val minus by lazy {
        g(
            "minus",
            "############", "############",
        )
    }

    /** Even: neither side is faster or better. */
    val equal by lazy {
        g(
            "equal",
            "##########", "##########", "..........", "..........", "##########", "##########",
        )
    }

    /** From the old value to the new one. */
    val arrowRight by lazy {
        g(
            "arrowRight",
            ".......#...", ".......##..", "###########", "###########", ".......##..", ".......#...",
        )
    }

    /** A nature raises this stat. */
    val raise by lazy {
        g(
            "raise",
            "...##...", "..####..", ".######.", "########", "..####..", "..####..", "..####..",
        )
    }

    /** A nature lowers this stat. */
    val lower by lazy {
        g(
            "lower",
            "..####..", "..####..", "..####..", "########", ".######.", "..####..", "...##...",
        )
    }

    /** Up since last time: a place in the ranking, points of usage. */
    val moveUp by lazy {
        g(
            "moveUp",
            "...#...", "..###..", ".#####.", "#######",
        )
    }

    /** Down since last time. */
    val moveDown by lazy {
        g(
            "moveDown",
            "#######", ".#####.", "..###..", "...#...",
        )
    }

    /** Opens a list or more text. */
    val chevronDown by lazy {
        g(
            "chevronDown",
            "##......##", "###....###", ".###..###.", "..######..", "...####...", "....##....",
        )
    }

    /** Opens a page. */
    val chevronRight by lazy {
        g(
            "chevronRight",
            "##....", "###...", "####..", ".####.", "..####", "...###", "...###", "..####", ".####.", "####..", "###...",
            "##....",
        )
    }

    /** Closes what [chevronDown] opened. */
    val chevronUp by lazy {
        g(
            "chevronUp",
            "....##....", "...####...", "..######..", ".###..###.", "###....###", "##......##",
        )
    }

    /** Opens outside the app. */
    val external by lazy {
        g(
            "external",
            "......#####", "......#####", "######...##", "######..###", "##.....###.", "##....###..", "##...###...",
            "##...##..##", "##.......##", "##.......##", "##.......##", "###########", "###########",
        )
    }

    /** A row that can be dragged. */
    val grip by lazy {
        g(
            "grip",
            "############", "############", "............", "............", "############", "############", "............",
            "............", "############", "############",
        )
    }

    /** Locked. */
    val lock by lazy {
        g(
            "lock",
            "...####...", "..##..##..", "..#....#..", "..#....#..", "##########", "##########", "####..####", "####..####",
            "##########", "##########",
        )
    }

    /** Open. */
    val unlock by lazy {
        g(
            "unlock",
            "...####...", "..#....#..", ".......#..", ".......#..", "##########", "#........#", "#...##...#", "#...##...#",
            "#........#", "##########",
        )
    }

    /** Notes. */
    val note by lazy {
        g(
            "note",
            "###########", "#.........#", "#.#######.#", "#.........#", "#.#######.#", "#.........#", "#.####....#",
            "#.........#", "#.......###", "#.......##.", "#.......#..", "#########..",
        )
    }

    /** A player. */
    val person by lazy {
        g(
            "person",
            "...####...", "..######..", "..######..", "..######..", "...####...", "..........", ".########.", "##########",
            "##########",
        )
    }

    /** A folder. */
    val folder by lazy {
        g(
            "folder",
            ".######.........", "########........", "##....#########.", "##....##########", "##............##",
            "################", "##............##", "##............##", "##............##", "##............##",
            "################", ".##############.",
        )
    }

    /** Settings, in one colour beside the other bar glyphs. */
    val gear by lazy {
        g(
            "gear",
            "........#####.........", "........#####.........", "..####..#####.#####...", "..####..###########...",
            "..####.############...", "..#################...", ".....############.....", "....#####....#####....",
            "########......########", "#######........#######", "#######........#######", "#######........#######",
            "#######........#######", "...#####......#####...", "..#######....######...", "..#################...",
            "..#################...", "..####.############...", "..####..###########...", "........#####.........",
            "........#####.........", "........#####.........",
        )
    }

    /** What's new, in a bar: 21dp high. */
    val bell by lazy {
        g(
            "bell",
            "........##........", "........##........", ".......####.......", ".....########.....",
            "....##########....", "...####....####...", "...###......###...", "..####......####..",
            "..###........###..", "..###........###..", "..###........###..", "..###........###..",
            "..###........###..", "..###........###..", "..###........###..", "##################",
            "##################", "##################", "..................", "......######......",
            "......######......",
        )
    }

    /** An earlier search. */
    val clock by lazy {
        g(
            "clock",
            "......####......", "....########....", "..####....####..", "..##........##..",
            ".##....##....##.", ".##....##....##.", "##.....##.....##", "##.....##.....##",
            "##.....#####..##", "##.....#####..##", ".##..........##.", ".##..........##.",
            "..##........##..", "..####....####..", "....########....", "......####......",
        )
    }

    /** Edit or rename. */
    val pencil by lazy {
        g(
            "pencil",
            "...........##...", "..........####..", ".........######.", "........#.####..", ".......###.##...",
            "......#####.....", ".....#####......", "....#####.......", "...#####........", "..#####.........",
            "..####..........", "..###...........", "..#.............",
        )
    }

    /** Share as a picture. */
    val picture by lazy {
        g(
            "picture",
            "################", "################", "##............##", "##..##........##", "##..##....#...##",
            "##.......###..##", "##...#..#####.##", "##..###.########", "##.#############", "################",
            "################", "################",
        )
    }

    /** Print. */
    val printer by lazy {
        g(
            "printer",
            "...########..", "...#......#..", "...#......#..", "#############", "#...........#", "#.........#.#",
            "#...........#", "#############", ".#.########.#", "...#......#..", "...#.####.#..", "...########..",
        )
    }

    /** QR code. */
    val qr by lazy {
        g(
            "qr",
            "#####.#.#####", "#...#...#...#", "#.#.#.#.#.#.#", "#...#...#...#", "#####.#.#####", "......#......",
            "#.##.##.#.##.", "..#...#...#.#", "#####.#.##.#.", "#...#..#.#...", "#.#.#.##..##.", "#...#...#..##",
            "#####.#.##.#.",
        )
    }

    /** Delete. */
    val trash by lazy {
        g(
            "trash",
            ".....######.....", ".....#....#.....", "################", "................", "..############..",
            "..##..##..####..", "..##..##..####..", "..##..##..####..", "..##..##..####..", "..##..##..####..",
            "..##..##..####..", "..############..", "...##########...",
        )
    }

    /** Undo, in one colour. */
    val undo by lazy {
        g(
            "undo",
            "....##..........", "...###..........", "..####..........", ".###########....", "#############...",
            ".#############..", "..####.....###..", "...###......###.", "....##......###.", "............###.",
            "............###.", "...........###..", "....#########...", "....########....",
        )
    }

    /** Not allowed, or taken out. */
    val ban by lazy {
        g(
            "ban",
            "......####......", "....########....", "...##########...", "..####....####..", ".#####.....####.",
            ".######.....###.", "###..###.....###", "###...###....###", "###....###...###", "###.....###..###",
            ".###.....######.", ".####.....#####.", "..####....####..", "...##########...", "....########....",
            "......####......",
        )
    }

    /** Copy, in one colour. */
    val copy by lazy {
        g(
            "copy",
            "....##########..", "....##########..", "....##......##..", "....##......##..", "########....##..",
            "########....##..", "##....##....##..", "##....##....##..", "##....########..", "##....########..",
            "##....##........", "##....##........", "########........", "########........",
        )
    }

    /** Favourite, solid in one colour. */
    val star by lazy {
        g(
            "star",
            ".......##.......", ".......##.......", "......####......", "......####......", "################",
            ".##############.", "..############..", "...##########...", "...##########...", "..############..",
            "..#####..#####..", ".####......####.", ".##..........##.",
        )
    }

    /** Try again: a picture or a block that did not load. */
    val retry by lazy {
        g(
            "retry",
            "...######..##", "..########.##", ".##......####", "##.......####", "##......#####", "##...........",
            "##...........", "##.........##", ".##.......##.", "..#########..", "...#######...",
        )
    }

    /** Back, in a bar: 18dp high. */
    val back by lazy {
        g(
            "back",
            ".........###...............",
            "........####...............",
            ".......#####...............",
            "......#####................",
            ".....#####.................",
            "....#####..................",
            "...#####...................",
            "..#####....................",
            ".#####.....................",
            "###########################",
            "###########################",
            "###########################",
            ".#####.....................",
            "..#####....................",
            "...#####...................",
            "....#####..................",
            ".....#####.................",
            "......#####................",
            ".......#####...............",
            "........####...............",
            ".........###...............",
        )
    }

    /** Search: 22dp in a bar, 20 in a field. */
    val search by lazy {
        g(
            "search",
            "........................",
            "......######............",
            ".....########...........",
            "...############.........",
            "...####....####.........",
            "..###........###........",
            ".####........####.......",
            ".###..........###.......",
            ".###..........###.......",
            ".###..........###.......",
            ".###..........###.......",
            ".####........####.......",
            "..###........###........",
            "...####....#####........",
            "...##############.......",
            ".....#############......",
            "......######..#####.....",
            "...............#####....",
            "................#####...",
            ".................#####..",
            "..................#####.",
            "...................###..",
            "....................#...",
            "........................",
        )
    }

    /** Close, in a bar: 20dp. */
    val close by lazy {
        g(
            "close",
            "####................####",
            "####................####",
            "######............######",
            "######............######",
            "..######........######..",
            "..######........######..",
            "....######....######....",
            "....######....######....",
            "......############......",
            "......############......",
            "........########........",
            "........########........",
            "........########........",
            "........########........",
            "......############......",
            "......############......",
            "....######....######....",
            "....######....######....",
            "..######........######..",
            "..######........######..",
            "######............######",
            "######............######",
            "####................####",
            "####................####",
        )
    }

    /** A note about where numbers are from: a disc with an "i" cut out. */
    val info by lazy {
        g(
            "info",
            ".....####.....", "...########...", "..##########..", ".#####..#####.", ".#####..#####.", "##############", "#####...######",
            "######..######", "######..######", ".#####..#####.", ".####....####.", "..##########..", "...########...", ".....####.....",
        )
    }

    /** Help, in a bar: 22dp high. */
    val help by lazy {
        g(
            "help",
            ".......######.......",
            ".....##########.....",
            "...##############...",
            "...##############...",
            "..######....######..",
            ".#####........#####.",
            ".#####........#####.",
            ".####..........####.",
            "#####..........#####",
            "#####..........#####",
            "...............#####",
            "...............####.",
            "..............#####.",
            "..............#####.",
            "........##########..",
            "........#########...",
            "........######......",
            "........######......",
            "........#####.......",
            "........####........",
            "........####........",
            "....................",
            "....................",
            "....................",
            "........####........",
            "........####........",
            "........####........",
            "........####........",
        )
    }

    /** Filters: three sliders with their knobs. */
    val sliders by lazy {
        g(
            "sliders",
            "..........##....", "################", "################", "..........##....", "................", "....##..........", "################",
            "################", "....##..........", "................", "..........##....", "################", "################", "..........##....",
        )
    }

    /** Every glyph, for the debug gallery and the tests. */
    val all: List<Glyph> by lazy {
        listOf(
            check, watch, problem, clear, plus, minus, equal, arrowRight, raise, lower, moveUp, moveDown, chevronDown, chevronRight, chevronUp, external,
            grip, lock, unlock, note, person, folder, gear, pencil, picture, printer, qr, trash, undo, ban, copy, star, retry,
            back, search, close, info, help, sliders,
        )
    }
}

/**
 * [glyph] at [scale] dp a cell. The layout size is always that exact size. At 1dp a cell the cells are whole physical pixels, all
 * equally big, so the drawing may stand over its box by a hair. At any other scale the drawing has the exact size asked for: each edge
 * goes to its nearest physical pixel, so it stays sharp and one cell may be a pixel wider than the next. Decorative unless
 * [contentDescription] is set.
 */
@Composable
fun PixelGlyph(glyph: Glyph, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, scale: Float = 1f, contentDescription: String? = null) {
    Spacer(
        modifier.then(if (contentDescription == null) Modifier else Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image })
            .requiredSize((glyph.width * scale).dp, (glyph.height * scale).dp).drawBehind {
                val exact = scale * density
                val cell = if (scale == 1f) exact.roundToInt().coerceAtLeast(1).toFloat() else exact
                fun edge(cells: Int) = (cells * cell).roundToInt().toFloat()
                val left = ((size.width - glyph.width * cell) / 2).roundToInt()
                val top = ((size.height - glyph.height * cell) / 2).roundToInt()
                glyph.rows.forEachIndexed { y, row ->
                    var x = 0
                    while (x < row.length) {
                        if (row[x] != '#') { x++; continue }
                        val start = x
                        while (x < row.length && row[x] == '#') x++
                        drawRect(tint, Offset(left + edge(start), top + edge(y)), Size(edge(x) - edge(start), edge(y + 1) - edge(y)))
                    }
                }
            },
    )
}

/** [PixelGlyph] sized by its [height]. */
@Composable
fun PixelGlyph(glyph: Glyph, height: Dp, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, contentDescription: String? = null) =
    PixelGlyph(glyph, modifier, tint, height.value / glyph.height, contentDescription)
