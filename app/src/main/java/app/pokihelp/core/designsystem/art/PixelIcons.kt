package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt.outlineShape
import app.pokihelp.core.designsystem.art.PixelArt.shape
import app.pokihelp.core.designsystem.art.PixelArt.transpose
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 16x16 single-colour icons (black, tint at the call site). Original drawings. Names are the contract. */
object PixelIcons {
    private fun i(name: String, vararg rows: String): ImageVector = PixelArt.icon(name, rows.toList())
    private fun i(name: String, rows: List<String>): ImageVector = PixelArt.icon(name, rows)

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
    val calc by lazy {
        i("calc", "##########", "#........#", "#.######.#", "#.######.#", "#........#", "#.#.#.#..#", "#........#",
            "#.#.#.#..#", "#........#", "#.#.#.#..#", "#........#", "#.#.###..#", "##########")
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
        i("search", "..#####.....", ".#.....#....", "#.......#...", "#.......#...", "#.......#...", "#.......#...",
            ".#.....#....", "..#####.##..", "........###.", ".........###", "..........##")
    }
    val settings by lazy {
        i("settings", "..##........", "############", "..##........", "............", "........##..",
            "############", "........##..", "............", "....##......", "############", "....##......")
    }
    val back by lazy {
        i("back", "....#.......", "...#........", "..#.........", ".#..........", "############",
            ".#..........", "..#.........", "...#........", "....#.......")
    }
    val starFilled by lazy {
        i("star-filled", "......#......", "......#......", ".....###.....", ".....###.....", "#############",
            ".###########.", "..#########..", "...#######...", "...#######...", "..####.####..", "..###...###..", ".##.......##.")
    }
    val star by lazy {
        i("star", "......#......", ".....#.#.....", ".....#.#.....", "#####...#####", ".#.........#.",
            "..#.......#..", "...#.....#...", "...#.....#...", "..#...#...#..", "..#..#.#..#..", ".#..#...#..#.", ".###.....###.")
    }
    val compare by lazy {
        i("compare", "........#...", "........##..", "############", "........##..", "........#...",
            "...#........", "..##........", "############", "..##........", "...#........")
    }
    val swap by lazy {
        i("swap", "....#....", "...###...", "..#.#.#..", ".#..#..#.", "....#....", "....#....", "....#....",
            "....#....", "....#....", "....#....", ".#..#..#.", "..#.#.#..", "...###...", "....#....")
    }
    val physical by lazy {
        i("physical", "......#......", "..#...#...#..", "...#..#..#...", "....#.#.#....", ".....###.....",
            "#############", ".....###.....", "....#.#.#....", "...#..#..#...", "..#...#...#..", "......#......")
    }
    val special by lazy {
        val r1 = ring(13, 6.4, 5.2); val r2 = ring(13, 3.4, 2.2); val r3 = ring(13, 1.0, -1.0)
        i("special", shape(13, 13) { x, y -> r1(x, y) || r2(x, y) || r3(x, y) })
    }
    val status by lazy {
        val r = ring(13, 6.4, 5.2); val d = ring(13, 4.4, -1.0)
        i("status", shape(13, 13) { x, y -> r(x, y) || (d(x, y) && x >= 6) })
    }
    val check by lazy {
        i("check", "..........#", ".........##", "........##.", "#......##..", "##....##...", ".##..##....",
            "..####.....", "...##......")
    }
    val cross by lazy { i("cross", shape(11, 11) { x, y -> x == y || x + y == 10 }) }
    val info by lazy {
        val r = ring(13, 6.4, 5.2)
        i("info", shape(13, 13) { x, y -> r(x, y) || (x == 6 && y in 5..9) || (x == 6 && y == 3) || (y == 9 && x in 5..7) })
    }
    val gift by lazy {
        i("gift", "..###..###..", ".#..#..#..#.", "..###..###..", "############", "#....##....#",
            "############", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".#...##...#.", ".##########.")
    }
    val bolt by lazy {
        i("bolt", ".....####", "....####.", "...####..", "..####...", ".########", "########.", "...###...",
            "..###....", ".###.....", "###......")
    }
    val chevronDown by lazy {
        i("chevron-down", "##.......##", ".##.....##.", "..##...##..", "...##.##...", "....###....")
    }
    val chevronRight by lazy {
        i("chevron-right", transpose(listOf("##.......##", ".##.....##.", "..##...##..", "...##.##...", "....###....")))
    }
    val chevronUp by lazy {
        i("chevron-up", "....###....", "...##.##...", "..##...##..", ".##.....##.", "##.......##")
    }
    val download by lazy {
        i("download", ".....#.....", ".....#.....", ".....#.....", ".....#.....", "..#..#..#..", "...#.#.#...",
            "....###....", ".....#.....", "...........", "#.........#", "#.........#", "###########")
    }
    val refresh by lazy {
        i("refresh", "....#####.#..", "..##.....##..", ".#......###..", ".#...........", "#............", "#............",
            "#...........#", "#...........#", ".#.........#.", ".#.........#.", "..##.....##..", "....#####....")
    }
    val eyeOff by lazy {
        val lens = outlineShape(13, 11) { x, y -> abs(y - 5.0) <= 3.6 * (1 - ((x - 6.0) / 6.5).pow(2)) }
        val pupil = shape(13, 11) { x, y -> hypot(x - 6.0, y - 5.0) <= 1.6 }
        i("eye-off", List(11) { y -> String(CharArray(13) { x -> if (lens[y][x] == '#' || pupil[y][x] == '#' || x == y + 1) '#' else '.' }) })
    }
    val plus by lazy { i("plus", shape(11, 11) { x, y -> x == 5 || y == 5 }) }
    val minus by lazy { i("minus", "###########", "###########") }
    val sparkle by lazy {
        i("sparkle", shape(11, 11) { x, y -> sqrt(abs(x - 5.0)) + sqrt(abs(y - 5.0)) <= 1.766 * 1.0 + 0.55 })
    }
    val warn by lazy {
        i("warn", shape(13, 11) { x, y ->
            val half = y * 0.6
            val l = (6 - half).roundToInt(); val r = (6 + half).roundToInt()
            x == l || x == r || y == 10 || (x == 6 && y in 3..6) || (x == 6 && y == 8)
        })
    }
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
        i("copy", shape(12, 13) { x, y ->
            val front = x in 0..8 && y in 4..12 && (x == 0 || x == 8 || y == 4 || y == 12)
            val back = x in 3..11 && y in 0..8 && (x == 3 || x == 11 || y == 0 || y == 8) && !(x <= 8 && y >= 4)
            front || back
        })
    }
    val calendar by lazy {
        i("calendar", "..#......#..", "############", "############", "#..........#", "#.##.##.##.#", "#..........#",
            "#.##.##.##.#", "#..........#", "#.##.##....#", "#..........#", "############")
    }
    val card by lazy {
        i("card", "#############", "#...........#", "#.####.####.#", "#.#..#......#", "#.#..#.####.#",
            "#.####......#", "#.....####..#", "#...........#", "#############")
    }
    val shield by lazy {
        i("shield", "###########", "#.........#", "#.........#", "#.........#", "#.........#", "#.........#",
            ".#.......#.", ".#.......#.", "..#.....#..", "...#...#...", "....#.#....", ".....#.....")
    }
    val clock by lazy {
        val r = ring(13, 6.4, 5.2)
        i("clock", shape(13, 13) { x, y -> r(x, y) || (x == 6 && y in 2..6) || (y == 6 && x in 6..9) })
    }
    val bars by lazy {
        i("bars", "############", "############", "............", "#########...", "#########...", "............",
            "######......", "######......", "............", "###.........", "###.........")
    }

    /** Every icon by its contract name (camelCase). */
    val all: Map<String, ImageVector> by lazy {
        mapOf(
            "home" to home, "dex" to dex, "calc" to calc, "teams" to teams, "meta" to meta, "search" to search,
            "settings" to settings, "back" to back, "starFilled" to starFilled, "star" to star, "compare" to compare,
            "swap" to swap, "physical" to physical, "special" to special, "status" to status, "check" to check,
            "cross" to cross, "info" to info, "gift" to gift, "bolt" to bolt, "chevronDown" to chevronDown,
            "chevronRight" to chevronRight, "chevronUp" to chevronUp, "download" to download, "refresh" to refresh, "eyeOff" to eyeOff, "plus" to plus, "minus" to minus, "sparkle" to sparkle, "warn" to warn,
            "user" to user, "news" to news, "trophy" to trophy, "flame" to flame, "cloudOff" to cloudOff,
            "copy" to copy, "calendar" to calendar, "card" to card, "shield" to shield, "clock" to clock, "bars" to bars,
        )
    }
}
