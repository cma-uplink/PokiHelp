package app.pokihelp.core.designsystem.art

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * Writes the launcher icon and splash vectors from the owner's Lantern glow icon (docs/brand/src/icons.txt, `@icon lantern-glow`),
 * so they can never drift from the chosen art. Output is deterministic (grid order, fixed formatting).
 */
internal object IconXml {
    /** 108dp adaptive-icon canvas at 1dp per unit; one grid cell is [CELL] units, so the 36-cell grids cover it edge to edge. */
    const val ICON_VIEWPORT = 108
    const val ICON_UNIT_DP = 1
    const val CELL = 3

    /** The 66dp safe zone every mask keeps, in viewport units. */
    const val SAFE_MIN = 21
    const val SAFE_MAX = 87

    /** 288dp Android 12 splash canvas at 1.5dp per unit, inside the 192dp circle; the lantern sits centred at [SPLASH_CELL] units a cell. */
    const val SPLASH_VIEWPORT = 192
    const val SPLASH_DP = 288
    const val SPLASH_CELL = 4

    /** The concept's palette. K is the line; on a dark page the splash swaps its outer K for the light rim [RIM]. */
    private val PALETTE = mapOf(
        'K' to 0x2A1F35, 'A' to 0x00566F, 'B' to 0x0A6C83, 'J' to 0x16829A, 'M' to 0x24305C,
        'G' to 0xFFC83D, 'Y' to 0xFFE38A, 'C' to 0xFFF8E6, 'O' to 0xC99418, 'N' to 0x3A4C88,
    )
    private const val RIM = 0x8A8FC4

    /** Teal glow rings, full bleed. */
    val BG = listOf(
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAABBBBBBBBAAAAAAAAAAAAAA",
        "AAAAAAAAAAABBBBBBBBBBBBBBAAAAAAAAAAA",
        "AAAAAAAAAABBBBBBBBBBBBBBBBAAAAAAAAAA",
        "AAAAAAAABBBBBBBBBBBBBBBBBBBBAAAAAAAA",
        "AAAAAAABBBBBBBBBBBBBBBBBBBBBBAAAAAAA",
        "AAAAAABBBBBBBBJJJJJJJJBBBBBBBBAAAAAA",
        "AAAAAABBBBBBJJJJJJJJJJJJBBBBBBAAAAAA",
        "AAAAABBBBBBJJJJJJJJJJJJJJBBBBBBAAAAA",
        "AAAABBBBBBJJJJJJJJJJJJJJJJBBBBBBAAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAABBBBBJJJJJJJJJJJJJJJJJJJJBBBBBAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAAABBBBBJJJJJJJJJJJJJJJJJJBBBBBAAAA",
        "AAAABBBBBBJJJJJJJJJJJJJJJJBBBBBBAAAA",
        "AAAAABBBBBBJJJJJJJJJJJJJJBBBBBBAAAAA",
        "AAAAAABBBBBBJJJJJJJJJJJJBBBBBBAAAAAA",
        "AAAAAABBBBBBBBJJJJJJJJBBBBBBBBAAAAAA",
        "AAAAAAABBBBBBBBBBBBBBBBBBBBBBAAAAAAA",
        "AAAAAAAABBBBBBBBBBBBBBBBBBBBAAAAAAAA",
        "AAAAAAAAAABBBBBBBBBBBBBBBBAAAAAAAAAA",
        "AAAAAAAAAAABBBBBBBBBBBBBBAAAAAAAAAAA",
        "AAAAAAAAAAAAAABBBBBBBBAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
    )

    /** The chunky lantern: navy roof and base, gold glass with a cream flame, a dark-gold side. */
    val FG = listOf(
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "................KKKK................",
        "...............KKKKKK...............",
        ".............KKKNNNNKKK.............",
        "............KNNNNNNNNNNK............",
        "...........KNNNNNNNNNNNNK...........",
        "..........KNMMMMMMMMMMMMMK..........",
        "...........KKKKKKKKKKKKKOK..........",
        "...........KGGKGGGGGKGGKOK..........",
        "...........KYGKGGYGGKYGKOK..........",
        "...........KYGKGYYGGKYGKOK..........",
        "...........KYGKYYYYGKGGKOK..........",
        "...........KGGKYCCYGKGGKOK..........",
        "...........KGGKYCCYGKGGKOK..........",
        "...........KGGKYCYYGKGGKOK..........",
        "...........KGGKGYYGGKGGKOK..........",
        "...........KGGKGGGGGKGGKOK..........",
        "...........KGGKGGGGGKGGKK...........",
        "..........KNNNNNNNNNNNNNNK..........",
        "..........KNNNNNNNNNNNNNNK..........",
        "...........KMMMMMMMMMMMMK...........",
        "............KKKKKKKKKKKK............",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
    )

    /** The themed icon's own plainer drawing: one colour, with the glass and the bars cut out. */
    val MONO = listOf(
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "................MMMM................",
        ".............MMMMMMMMMM.............",
        "............MMMMMMMMMMMM............",
        "...........MMMMMMMMMMMMMM...........",
        "........................M...........",
        "............MM.MMMMM.MM.M...........",
        ".............M.MM.MM..M.M...........",
        ".............M.M..MM..M.M...........",
        ".............M.....M.MM.M...........",
        "............MM.....M.MM.M...........",
        "............MM.....M.MM.M...........",
        "............MM.....M.MM.M...........",
        "............MM.M..MM.MM.M...........",
        "............MM.MMMMM.MM.M...........",
        "............MM.MMMMM.MM.............",
        "...........MMMMMMMMMMMMMM...........",
        "...........MMMMMMMMMMMMMM...........",
        "............MMMMMMMMMMMM............",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
        "....................................",
    )

    /** [grid] as pixels, one per cell. */
    fun cells(grid: List<String>): Pixels = Array(grid.size) { y -> IntArray(grid[y].length) { x -> PALETTE[grid[y][x]]?.let { it or SOLID } ?: 0 } }

    /** [px] with every line pixel that touches the outside turned to the light rim, as the mascot's renderer does on dark pages. */
    fun rimmed(px: Pixels): Pixels = Array(px.size) { y ->
        IntArray(px[y].size) { x ->
            fun clear(i: Int, j: Int) = px.getOrNull(j)?.getOrNull(i)?.let { it == 0 } ?: true
            val c = px[y][x]
            if (c == (PALETTE.getValue('K') or SOLID) && (clear(x - 1, y) || clear(x + 1, y) || clear(x, y - 1) || clear(x, y + 1))) RIM or SOLID else c
        }
    }

    /** Where the splash lantern goes: its drawn cells centred on the canvas. */
    val splashOrigin: Pair<Int, Int> by lazy {
        val b = cells(FG).bounds()!!
        val c = SPLASH_VIEWPORT / 2
        (c - (b[0] + b[2] + 1) * SPLASH_CELL / 2) to (c - (b[1] + b[3] + 1) * SPLASH_CELL / 2)
    }

    private const val SOLID = 0xFF shl 24
    private const val HEADER =
        "Generated by IconXmlTest from the Lantern glow icon. Do not edit: run ./gradlew testDebugUnitTest -PregenIcons to regenerate."

    private class P(val color: String, val data: String)

    fun foreground(): String = vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, paths(cells(FG), CELL, 0, 0))

    fun background(): String = vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, paths(cells(BG), CELL, 0, 0))

    /** One colour; the system recolours it from alpha. */
    fun monochrome(): String = vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, listOf(P("#FFFFFF", runs(cells(MONO), CELL, 0, 0) { it != 0 })))

    fun splash(dark: Boolean = false): String {
        val (ox, oy) = splashOrigin
        return vector(SPLASH_DP, SPLASH_VIEWPORT, paths(if (dark) rimmed(cells(FG)) else cells(FG), SPLASH_CELL, ox, oy))
    }

    /** One path per colour, in the order the colours first appear. */
    private fun paths(px: Pixels, cell: Int, ox: Int, oy: Int): List<P> =
        px.flatMap { it.toList() }.filter { it != 0 }.distinct().map { c -> P("#%06X".format(c and 0xFFFFFF), runs(px, cell, ox, oy) { it == c }) }

    /** Horizontal runs of [take] pixels as closed rects [cell] units tall, moved by ([ox], [oy]) units. */
    private fun runs(px: Pixels, cell: Int, ox: Int, oy: Int, take: (Int) -> Boolean): String = buildString {
        px.forEachIndexed { y, row ->
            var x = 0
            while (x < row.size) {
                if (!take(row[x])) { x++; continue }
                val start = x
                while (x < row.size && take(row[x])) x++
                val w = (x - start) * cell
                append("M${ox + start * cell},${oy + y * cell}h${w}v${cell}h-${w}z")
            }
        }
    }

    private fun vector(sizeDp: Int, viewport: Int, paths: List<P>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        append("<!-- $HEADER -->\n")
        append("<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n")
        append("    android:width=\"${sizeDp}dp\"\n")
        append("    android:height=\"${sizeDp}dp\"\n")
        append("    android:viewportWidth=\"$viewport\"\n")
        append("    android:viewportHeight=\"$viewport\">\n")
        for (p in paths) {
            append("    <path\n")
            append("        android:fillColor=\"${p.color}\"\n")
            append("        android:pathData=\"${p.data}\" />\n")
        }
        append("</vector>\n")
    }
}

/**
 * Golden check for generated resources under [res]. A missing file is written from the generator and the run fails, asking
 * for a review; an existing file must equal the generator's output exactly (line endings normalised). When [regen] is on
 * (-PregenIcons, passed to the test JVM as system property regenIcons=true) a file that differs is overwritten instead.
 */
internal fun checkGolden(res: File, files: Map<String, String>, regen: Boolean = System.getProperty("regenIcons") == "true") {
    assertTrue("wrong working directory", res.isDirectory)
    val written = mutableListOf<String>()
    for ((path, xml) in files) {
        val f = File(res, path)
        if (!f.exists()) {
            f.parentFile.mkdirs()
            f.writeText(xml)
            written += path
            continue
        }
        val old = f.readText().replace("\r\n", "\n")
        if (regen && old != xml) { f.writeText(xml); continue }
        assertEquals("$path drifted from the generator: run ./gradlew testDebugUnitTest -PregenIcons to regenerate", xml, old)
    }
    assertTrue("Wrote $written from the generator: review them, then run the tests again", written.isEmpty())
}
