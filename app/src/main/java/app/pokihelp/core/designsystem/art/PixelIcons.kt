package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt.outlineShape
import app.pokihelp.core.designsystem.art.PixelArt.shape
import app.pokihelp.core.designsystem.art.PixelArt.transpose
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 16x16 icons, original drawings. Names are the contract. Utility glyphs are single colour (black, tinted at the call site)
 * with 2-art-px strokes; the action glyphs and status marks in [coloured] carry their own voxel-ramp fill and a 1px ink outline
 * (no tint); the [shaded] arrows are greys that the tint multiplies.
 */
object PixelIcons {
    private fun i(name: String, vararg rows: String): ImageVector = PixelArt.icon(name, rows.toList())
    private fun i(name: String, rows: List<String>): ImageVector = PixelArt.icon(name, rows)

    /** 2x2 dilation: a 1px line drawing becomes 2 art px thick (one px wider and taller). */
    internal fun bold(rows: List<String>): List<String> {
        val h = rows.size; val w = rows[0].length
        fun on(x: Int, y: Int) = y in 0 until h && x in 0 until w && rows[y][x] == '#'
        return List(h + 1) { y -> String(CharArray(w + 1) { x -> if (on(x, y) || on(x - 1, y) || on(x, y - 1) || on(x - 1, y - 1)) '#' else '.' }) }
    }
    private fun b(name: String, vararg rows: String): ImageVector = PixelArt.icon(name, bold(rows.toList()))
    private fun b(name: String, rows: List<String>): ImageVector = PixelArt.icon(name, bold(rows))

    /**
     * Mask (at most 14x14) centred on 16x16: mask pixels take the ramp (light top edge, dark bottom edge, mid between),
     * every empty pixel touching the mask side-on becomes ink, so the glyph reads on any background.
     */
    internal fun colourise(mask: List<String>, h: Color, m: Color, l: Color, ink: Color = VoxelIcons.INK): Pair<List<String>, Map<Char, Color>> {
        require(mask.size <= 14 && mask[0].length <= 14) { "mask must leave room for the outline" }
        val g = PixelArt.centered(mask, 16)
        fun on(x: Int, y: Int) = y in 0 until 16 && x in 0 until 16 && g[y][x] == '#'
        val rows = List(16) { y ->
            String(CharArray(16) { x ->
                when {
                    on(x, y) -> if (!on(x, y - 1)) 'h' else if (!on(x, y + 1)) 'l' else 'm'
                    on(x - 1, y) || on(x + 1, y) || on(x, y - 1) || on(x, y + 1) -> 'k'
                    else -> '.'
                }
            })
        }
        return rows to mapOf('k' to ink, 'h' to h, 'm' to m, 'l' to l)
    }
    private fun c(name: String, mask: List<String>, r: VoxelIcons.Ramp): ImageVector =
        colourise(mask, r.h, r.m, r.l).let { (rows, palette) -> PixelArt.grid(name, rows, palette) }

    private fun ring(size: Int, outer: Double, inner: Double): (Int, Int) -> Boolean {
        val c = (size - 1) / 2.0
        return { x, y -> hypot(x - c, y - c).let { it <= outer && it > inner } }
    }

    val home by lazy {
        i("home", ".....##.....", "....####....", "...##..##...", "..##....##..", ".##......##.", "##........##",
            ".#........#.", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".##########.")
    }
    val dex by lazy {
        i("dex", "##########", "#........#", "#.######.#", "#.#....#.#", "#.#....#.#", "#.######.#", "#........#",
            "#...##...#", "#........#", "#.##..##.#", "#........#", "#........#", "##########")
    }
    /** Gold calculator: dark screen, cream keys, one red key; ink outline. Coloured action glyph. */
    val calc by lazy {
        val (rows, palette) = colourise(List(13) { "##########" }, VoxelIcons.GOLD.h, VoxelIcons.GOLD.m, VoxelIcons.GOLD.l)
        // Body spans x 3..12, y 1..13 on the 16-grid; screen and a 3x3 block of 2x2 keys sit inside it.
        val detail = rows.mapIndexed { y, row ->
            String(CharArray(16) { x ->
                val kx = x - 4; val ky = y - 5
                when {
                    y in 2..3 && x in 4..11 -> 's'
                    ky in 0..7 && kx in 0..7 && kx % 3 != 2 && ky % 3 != 2 -> if (kx >= 6 && ky >= 6) 'r' else 'w'
                    else -> row[x]
                }
            })
        }
        PixelArt.grid("calc", detail, palette + mapOf('s' to Color(0xFF1C2A2A), 'w' to VoxelIcons.CRT, 'r' to VoxelIcons.RED.m))
    }
    val teams by lazy {
        i("teams", "#####..#####", "#...#..#...#", "#...#..#...#", "#####..#####", "............",
            "#####..#####", "#...#..#...#", "#...#..#...#", "#####..#####")
    }
    val meta by lazy {
        i("meta", "..........##", "..........##", "......##..##", "......##..##", "......##..##", "..##..##..##",
            "..##..##..##", "..##..##..##", "..##..##..##", "............", "############")
    }
    val search by lazy {
        b("search", "..#####.....", ".#.....#....", "#.......#...", "#.......#...", "#.......#...", "#.......#...",
            ".#.....#....", "..#####.##..", "........###.", ".........###", "..........##")
    }
    /** Three dots in a row: "more options" (the header's More and every row menu). */
    val more: ImageVector by lazy { PixelArt.icon("more", bold(shape(12, 2) { x, _ -> x % 5 < 2 })) }
    val externalLink by lazy {
        b("externalLink", "......######", "..........##", "#####....#.#", "#.......#..#", "#......#...#", "#.....#....#",
            "#....#......", "#........#..", "#........#..", "#........#..", "#........#..", "##########..")
    }
    val settings by lazy {
        i("settings", "..##........", "############", "..##........", "............", "........##..",
            "############", "........##..", "............", "....##......", "############", "....##......")
    }
    val back by lazy {
        b("back", "....#.......", "...#........", "..#.........", ".#..........", "############",
            ".#..........", "..#.........", "...#........", "....#.......")
    }
    val starFilled by lazy {
        c("star-filled", bold(listOf("......#......", "......#......", ".....###.....", ".....###.....", "#############",
            ".###########.", "..#########..", "...#######...", "...#######...", "..####.####..", "..###...###..", ".##.......##.")), VoxelIcons.GOLD)
    }
    val star by lazy {
        b("star", "......#......", ".....#.#.....", ".....#.#.....", "#####...#####", ".#.........#.",
            "..#.......#..", "...#.....#...", "...#.....#...", "..#...#...#..", "..#..#.#..#..", ".#..#...#..#.", ".###.....###.")
    }
    val compare by lazy {
        c("compare", bold(listOf("........#...", "........##..", "############", "........##..", "........#...",
            "...#........", "..##........", "############", "..##........", "...#........")), VoxelIcons.BLUE)
    }
    val swap by lazy {
        c("swap", bold(listOf("....#....", "...###...", "..#.#.#..", ".#..#..#.", "....#....", "....#....", "....#....",
            "....#....", "....#....", ".#..#..#.", "..#.#.#..", "...###...", "....#....")), VoxelIcons.BLUE)
    }
    val physical by lazy {
        b("physical", "......#......", "..#...#...#..", "...#..#..#...", "....#.#.#....", ".....###.....",
            "#############", ".....###.....", "....#.#.#....", "...#..#..#...", "..#...#...#..", "......#......")
    }
    val special by lazy {
        val r1 = ring(14, 6.9, 4.9); val r3 = ring(14, 2.1, -1.0) // 2px ring around a 4px dot
        i("special", shape(14, 14) { x, y -> r1(x, y) || r3(x, y) })
    }
    val status by lazy {
        val r = ring(14, 6.9, 4.9); val d = ring(14, 3.6, -1.0)
        i("status", shape(14, 14) { x, y -> r(x, y) || (d(x, y) && x >= 7) })
    }
    // The status marks are 2.5D, drawn by [StatusArt] on every grid.
    val check by lazy { StatusArt.check(16) }
    val cross by lazy { StatusArt.cross(16) }
    /**
     * UI audit A7: the dismiss cross, one colour (tinted at the call site, the ink by default), for close and clear buttons.
     * The red [cross] stays for wrong answers and knocked-out marks. Not in [all]: it is a utility glyph, not a contract icon.
     */
    val close by lazy {
        b("close", "#.........#", ".#.......#.", "..#.....#..", "...#...#...", "....#.#....", ".....#.....",
            "....#.#....", "...#...#...", "..#.....#..", ".#.......#.", "#.........#")
    }
    val info by lazy { StatusArt.info(16) }
    val gift by lazy {
        i("gift", "..###..###..", ".#..#..#..#.", "..###..###..", "############", "#....##....#",
            "############", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".##########.")
    }
    val bolt by lazy {
        i("bolt", ".....####", "....####.", "...####..", "..####...", ".########", "########.", "...###...",
            "..###....", ".###.....", "###......")
    }
    val chevronDown by lazy {
        b("chevron-down", "##.......##", ".##.....##.", "..##...##..", "...##.##...", "....###....")
    }
    val chevronRight by lazy {
        b("chevron-right", transpose(listOf("##.......##", ".##.....##.", "..##...##..", "...##.##...", "....###....")))
    }
    val chevronUp by lazy {
        b("chevron-up", "....###....", "...##.##...", "..##...##..", ".##.....##.", "##.......##")
    }
    /** Solid up arrow: the raised-stat mark, shaded greys that callers tint (always beside the stat's name). */
    val arrowUp by lazy { StatusArt.arrowUp(16) }
    val arrowDown by lazy { StatusArt.arrowDown(16) }
    val download by lazy {
        b("download", ".....#.....", ".....#.....", ".....#.....", ".....#.....", "..#..#..#..", "...#.#.#...",
            "....###....", ".....#.....", "...........", "#.........#", "#.........#", "###########")
    }
    private val refreshLines = listOf(
        "....#####.#..", "..##.....##..", ".#......###..", ".#...........", "#............", "#............",
        "#...........#", "#...........#", ".#.........#.", ".#.........#.", "..##.....##..", "....#####....",
    )
    val refresh by lazy {
        c("refresh", bold(refreshLines), VoxelIcons.GREEN)
    }
    /** Restore: the refresh arrow turned back (anticlockwise) and blue, so it never reads as "check again". */
    val restore by lazy { c("restore", bold(refreshLines.map { it.reversed() }), VoxelIcons.BLUE) }
    val eyeOff by lazy {
        val lens = outlineShape(13, 11) { x, y -> abs(y - 5.0) <= 3.6 * (1 - ((x - 6.0) / 6.5).pow(2)) }
        val pupil = shape(13, 11) { x, y -> hypot(x - 6.0, y - 5.0) <= 1.6 }
        b("eye-off", List(11) { y -> String(CharArray(13) { x -> if (lens[y][x] == '#' || pupil[y][x] == '#' || x == y + 1) '#' else '.' }) })
    }
    val plus by lazy { c("plus", shape(12, 12) { x, y -> x in 5..6 || y in 5..6 }, VoxelIcons.GREEN) }
    val minus by lazy { c("minus", listOf("############", "############"), VoxelIcons.RED) }
    val sparkle by lazy {
        b("sparkle", shape(11, 11) { x, y -> sqrt(abs(x - 5.0)) + sqrt(abs(y - 5.0)) <= 1.766 * 1.0 + 0.55 })
    }
    /** The shiny toggle of a sprite pop-up: a four-point twinkle, outlined for normal colours and [twinkleFilled] for shiny. */
    val twinkle by lazy { i("twinkle", PixelArt.strokeShape(15, 15, 1, PixelArt.twinkle(7.0))) }
    val twinkleFilled by lazy { i("twinkle-filled", shape(15, 15, PixelArt.twinkle(7.0))) }
    /** Weak / warning: gold triangle with an engraved "!". */
    val warn by lazy { StatusArt.warn(16) }
    /** Weak ×4: the triangle with "!!". */
    val warnDouble by lazy { StatusArt.warnDouble(16) }
    val user by lazy {
        i("user", "...####...", "..#....#..", "..#....#..", "..#....#..", "...####...", "..........",
            ".########.", "#........#", "#........#", "##########")
    }
    val news by lazy {
        i("news", "###########", "#.........#", "#.#######.#", "#.........#", "#.###.###.#", "#.........#",
            "#.###.###.#", "#.........#", "#.###.###.#", "#.........#", "###########")
    }
    val trophy by lazy {
        i("trophy", ".##########.", "###......###", "#.#......#.#", "#.#......#.#", "###......###", ".##......##.",
            "..#......#..", "...#....#...", "....####....", ".....##.....", ".....##.....", "...######...", "..########..")
    }
    val flame by lazy {
        i("flame", ".....#....", "....##....", "...###..#.", "...####.##", "..########", ".####.####",
            ".###...###", ".###...###", "..##...##.", "..#######.", "...#####..")
    }
    val cloudOff by lazy {
        fun cloud(x: Int, y: Int): Boolean {
            fun disc(cx: Double, cy: Double, r: Double) = hypot(x - cx, y - cy) <= r
            return disc(4.0, 6.0, 3.6) || disc(8.0, 4.0, 4.2) || disc(11.0, 6.0, 3.2) || (x in 3..11 && y in 6..9)
        }
        val outline = outlineShape(14, 10, ::cloud)
        val slash = shape(14, 10) { x, y -> x == (1 + y * 1.3).roundToInt() }
        i("cloud-off", List(10) { y -> String(CharArray(14) { x -> if (outline[y][x] == '#' || slash[y][x] == '#') '#' else '.' }) })
    }
    val copy by lazy {
        c("copy", bold(shape(12, 13) { x, y ->
            val front = x in 0..8 && y in 4..12 && (x == 0 || x == 8 || y == 4 || y == 12)
            val back = x in 3..11 && y in 0..8 && (x == 3 || x == 11 || y == 0 || y == 8) && !(x <= 8 && y >= 4)
            front || back
        }), VoxelIcons.PURPLE)
    }
    val calendar by lazy {
        i("calendar", "..#......#..", "############", "############", "#..........#", "#.##.##.##.#", "#..........#",
            "#.##.##.##.#", "#..........#", "#.##.##....#", "#..........#", "############")
    }
    val card by lazy {
        i("card", "#############", "#...........#", "#.####.####.#", "#.#..#......#", "#.#..#.####.#",
            "#.####......#", "#.....####..#", "#...........#", "#############")
    }
    /** Resists / survives: faceted blue shield. */
    val shield by lazy { StatusArt.shield(16) }
    /** Resists ×¼: two shields. */
    val shieldDouble by lazy { StatusArt.shieldDouble(16) }
    /** Immune: purple shield with a null sign. */
    val immune by lazy { StatusArt.immune(16) }
    /** Expand: four corner arrows pointing out, "open this bigger". */
    val expand by lazy {
        b("expand", shape(11, 11) { x, y ->
            val u = minOf(x, 10 - x); val v = minOf(y, 10 - y)
            (u == 0 && v <= 2) || (v == 0 && u <= 2) || (u == v && u <= 3)
        })
    }
    val clock by lazy {
        val r = ring(13, 6.4, 5.2)
        b("clock", shape(13, 13) { x, y -> r(x, y) || (x == 6 && y in 3..6) || (y == 6 && x in 6..8) })
    }
    val bars by lazy {
        i("bars", "############", "############", "............", "#########...", "#########...", "............",
            "######......", "######......", "............", "###.........", "###.........")
    }

    /** What's new (Home's top bar): a bell, drawn 2 art px thick like search. */
    val bell by lazy {
        b("bell", ".....#.....", "...#####...", "..#.....#..", "..#.....#..", "..#.....#..", "..#.....#..",
            ".#.......#.", "#.........#", "###########", "...........", "...........", "....###....")
    }

    /** Action glyphs with their own colour: [PixelIcon] skips the tint for these (keeping only its alpha). */
    internal val coloured: List<ImageVector> by lazy {
        listOf(starFilled, calc, compare, swap, refresh, restore, copy, cross, plus, minus, info, check, warn, warnDouble, shield, shieldDouble, immune)
    }

    /** The coloured glyphs and every Wardeko icon: a registry icon in a button or sheet row keeps its colours instead of a flat tint. */
    internal fun isColoured(icon: ImageVector): Boolean = coloured.any { it === icon } || WardekoIcons.all.any { it === icon }

    /** Shaded greys: [PixelIcon] multiplies these by the tint (keeping their light and shade) instead of filling them flat. */
    internal val shaded: List<ImageVector> by lazy { listOf(arrowUp, arrowDown) }

    internal fun isShaded(icon: ImageVector): Boolean = shaded.any { it === icon }

    /** Every icon by its contract name (camelCase). */
    val all: Map<String, ImageVector> by lazy {
        mapOf(
            "home" to home, "dex" to dex, "calc" to calc, "teams" to teams, "meta" to meta, "search" to search, "externalLink" to externalLink,
            "settings" to settings, "back" to back, "starFilled" to starFilled, "star" to star, "compare" to compare,
            "swap" to swap, "physical" to physical, "special" to special, "status" to status, "check" to check,
            "cross" to cross, "info" to info, "gift" to gift, "bolt" to bolt, "chevronDown" to chevronDown,
            "chevronRight" to chevronRight, "chevronUp" to chevronUp, "arrowUp" to arrowUp, "arrowDown" to arrowDown, "download" to download, "refresh" to refresh, "restore" to restore, "eyeOff" to eyeOff, "plus" to plus, "minus" to minus, "sparkle" to sparkle, "warn" to warn,
            "user" to user, "news" to news, "trophy" to trophy, "flame" to flame, "cloudOff" to cloudOff,
            "copy" to copy, "calendar" to calendar, "card" to card, "shield" to shield, "clock" to clock, "bars" to bars, "bell" to bell,
            "warnDouble" to warnDouble, "shieldDouble" to shieldDouble, "immune" to immune, "expand" to expand, "twinkle" to twinkle, "twinkleFilled" to twinkleFilled,
        )
    }
}
