package app.pokihelp.core.designsystem.art

import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconXmlTest {
    private val res = File("src/main/res")

    /** Farthest corner of any pixel of [px] that [take] accepts from the middle of [viewport], in units, with the art at ([ox], [oy]). */
    private fun farthest(px: Pixels, ox: Int, oy: Int, viewport: Int, take: (x: Int, y: Int) -> Boolean): Double {
        val c = viewport / 2.0
        var far = 0.0
        px.forEachIndexed { y, row ->
            row.forEachIndexed { x, argb ->
                if (argb != 0 && take(x, y)) for (dx in 0..1) for (dy in 0..1) far = maxOf(far, hypot(ox + x + dx - c, oy + y + dy - c))
            }
        }
        return far
    }

    /** The icon, splash and status mark can never drift from their grids. */
    @Test fun checkedInIconMatchesTheGenerator() {
        checkGolden(
            res,
            mapOf(
                "drawable/ic_launcher_foreground.xml" to IconXml.foreground(),
                "drawable/ic_launcher_background.xml" to IconXml.background(),
                "drawable/ic_launcher_monochrome.xml" to IconXml.monochrome(),
                "drawable/ic_stat_wardeko.xml" to IconXml.statusMark(),
            ),
        )
    }

    @Test fun generatedFilesNameTheirSourceAndTheRegenCommand() {
        val icon = listOf(IconXml.foreground(), IconXml.background(), IconXml.monochrome())
        for (xml in icon) assertEquals(IconXml.header("the Data orb icon"), xml.lines()[1].removePrefix("<!-- ").removeSuffix(" -->"))
        for (xml in listOf(IconXml.splash(), IconXml.splash(dark = true))) assertTrue(xml.lines()[1], "from Jushi's idle pose" in xml.lines()[1])
        assertTrue("from Jushi's hood mark" in IconXml.statusMark().lines()[1])
        assertTrue(IconXml.header("x").contains("run ./gradlew testDebugUnitTest -PregenIcons to regenerate"))
    }

    /** The sphere's metal, the part that says what the icon is, lies inside the 66dp circle no mask cuts. */
    @Test fun sphereStaysInsideTheSafeCircle() {
        val px = IconXml.cells(IconXml.FG)
        assertTrue(IconXml.FG.sumOf { row -> row.count { it in DataOrbIcon.METAL } } > 200)
        val far = farthest(px, DataOrbIcon.FG_AT, DataOrbIcon.FG_AT, DataOrbIcon.BG_CELLS) { x, y -> IconXml.FG[y][x] in DataOrbIcon.METAL }
        assertTrue("farthest metal corner is ${far * IconXml.CELL}dp from the centre", far * IconXml.CELL <= 33.0)
    }

    /** Every cell of the orb layer and of the themed layer lies in the 66dp safe square (21..87 of the 108 viewport). */
    @Test fun orbKeepsToTheSafeSquare() {
        for (grid in listOf(IconXml.FG, IconXml.MONO)) grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '.') return@forEachIndexed
                for (u in listOf(IconXml.FG_ORIGIN + x * IconXml.CELL, IconXml.FG_ORIGIN + y * IconXml.CELL)) {
                    assertTrue("cell ($x, $y) is outside the safe zone", u >= IconXml.SAFE_MIN && u + IconXml.CELL <= IconXml.SAFE_MAX)
                }
            }
        }
    }

    /**
     * Never a Poke Ball: no arc runs across the ball (the meridian arcs are tilted, so a row only ever crosses a short piece of
     * one, far from a band through the middle), and no colour is red.
     */
    @Test fun neverReadsAsAPokeBall() {
        val sphere = IconXml.FG.map { row -> row.indexOfFirst { it == 'o' } to row.indexOfLast { it == 'o' } }
        for ((y, row) in IconXml.FG.withIndex()) {
            val (l, r) = sphere[y]
            if (l < 0 || r - l < 10) continue
            val longest = row.substring(l, r + 1).split(Regex("[^${DataOrbIcon.SEAMS}]")).maxOf { it.length }
            assertTrue("row $y has an arc $longest cells long across a ${r - l + 1}-cell sphere", longest * 2 < r - l + 1)
        }
        for ((key, argb) in DataOrbIcon.PALETTE.filterKeys { k -> IconXml.FG.any { k in it } }) {
            val red = argb shr 16 and 0xFF; val green = argb shr 8 and 0xFF
            assertTrue("'$key' is red", red - green < 90)
        }
    }

    /** The themed layer is the orb's own silhouette: it never draws outside the art and keeps most of the sphere. */
    @Test fun themedIconIsTheOrbSilhouette() {
        var fg = 0
        var mono = 0
        for (y in 0 until DataOrbIcon.FG_CELLS) for (x in 0 until DataOrbIcon.FG_CELLS) {
            val m = IconXml.MONO[y][x] != '.'
            if (m) assertTrue("themed cell ($x, $y) lies outside the art", IconXml.FG[y][x] != '.')
            if (IconXml.FG[y][x] in DataOrbIcon.METAL) fg++
            if (m && IconXml.FG[y][x] in DataOrbIcon.METAL) mono++
        }
        assertEquals("the themed layer keeps all the metal", fg, mono)
        assertTrue(IconXml.MONO.all { row -> row.all { it == '.' || it == 'M' } })
    }

    @Test fun iconGridsCoverTheCanvas() {
        assertEquals(108, IconXml.ICON_VIEWPORT * IconXml.ICON_UNIT_DP)
        assertEquals(108, IconXml.BG.size * IconXml.CELL)
        assertTrue(IconXml.BG.size == DataOrbIcon.BG_CELLS && IconXml.BG.all { it.length == DataOrbIcon.BG_CELLS })
        assertTrue(listOf(IconXml.FG, IconXml.MONO).all { g -> g.size == DataOrbIcon.FG_CELLS && g.all { it.length == DataOrbIcon.FG_CELLS } })
        assertTrue(IconXml.BG.all { row -> row.all { it in DataOrbIcon.BG_PALETTE } })
        assertTrue(IconXml.FG.all { row -> row.all { it == '.' || it in DataOrbIcon.PALETTE } })
    }

    /** The share cards' copy is the visible 72dp of the same grids: the glow at a corner, the glint on the sphere. */
    @Test fun shareCardPictureIsTheVisibleIcon() {
        val px = DataOrbIcon.pixels
        assertEquals(DataOrbIcon.SIZE * DataOrbIcon.SIZE, px.size)
        assertEquals(DataOrbIcon.BG_PALETTE.getValue(IconXml.BG[9][9]), px[0])
        val (fx, fy) = IconXml.FG.withIndex().firstNotNullOf { (y, row) -> row.indexOf('w').takeIf { it >= 0 }?.let { it to y } }
        val at = DataOrbIcon.FG_AT - 9
        assertEquals(DataOrbIcon.PALETTE.getValue('w'), px[(fy + at) * DataOrbIcon.SIZE + fx + at])
    }

    @Test fun manifestUsesTheAdaptiveIcon() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android:icon=\"@mipmap/ic_launcher\""))
        assertTrue(manifest.contains("android:roundIcon=\"@mipmap/ic_launcher_round\""))
        for (name in listOf("ic_launcher", "ic_launcher_round")) {
            val xml = File(res, "mipmap-anydpi-v26/$name.xml").readText()
            for (layer in listOf("background", "foreground", "monochrome")) {
                assertTrue("$name $layer", xml.contains("<$layer android:drawable=\"@drawable/ic_launcher_$layer\" />"))
            }
        }
    }

    /** The splash is Jushi's idle pose; on a dark page only his outline changes, to charcoal. */
    @Test fun checkedInSplashMatchesTheGenerator() = checkGolden(
        res, mapOf("drawable/splash_bitto.xml" to IconXml.splash(), "drawable-night/splash_bitto.xml" to IconXml.splash(dark = true)),
    )

    @Test fun darkSplashChangesOnlyTheOutline() {
        val light = IconXml.idle()
        val dark = IconXml.idle(dark = true)
        for (y in light.indices) for (x in light[y].indices) {
            val c = JushiSprite.IDLE[y][x]
            assertEquals("($x, $y)", if (c == 'o') JushiSprite.INK_DARK else light[y][x], dark[y][x])
        }
        assertTrue(light.any { row -> row.any { it == JushiSprite.INK } })
    }

    /** Jushi at 4.5dp a pixel on the 288dp canvas, centred, inside the 192dp circle. */
    @Test fun splashStaysInsideItsCircle() {
        val unitDp = IconXml.SPLASH_DP / IconXml.SPLASH_VIEWPORT.toDouble()
        assertEquals(0.75, unitDp, 0.0)
        val art = IconXml.idle().scaled(IconXml.SPLASH_CELL)
        val (ox, oy) = IconXml.splashOrigin
        val b = art.bounds()!!
        assertEquals(IconXml.SPLASH_VIEWPORT, ox + b[0] + ox + b[2] + 1)
        assertTrue(kotlin.math.abs(IconXml.SPLASH_VIEWPORT - (oy + b[1] + oy + b[3] + 1)) <= IconXml.SPLASH_CELL)
        val far = unitDp * farthest(art, ox, oy, IconXml.SPLASH_VIEWPORT) { _, _ -> true }
        assertTrue("farthest splash corner is ${far}dp from the centre", far <= 96.0)
        assertTrue("splash Jushi is only ${(b[3] - b[1] + 1) * unitDp}dp tall", (b[3] - b[1] + 1) * unitDp >= 120.0)
    }

    /** The status-bar mark: 24dp, white, with a clear 1dp edge. */
    @Test fun statusMarkIsWhiteAndPadded() {
        assertTrue(IconXml.STAT.size == IconXml.STAT_DP && IconXml.STAT.all { it.length == IconXml.STAT_DP })
        val b = IconXml.cells(IconXml.STAT, mapOf('M' to -1)).bounds()!!
        assertTrue(b.joinToString(), b.all { it in 1..IconXml.STAT_DP - 2 })
        assertTrue(IconXml.statusMark().contains("android:fillColor=\"#FFFFFF\"") && IconXml.statusMark().lines().count { "fillColor" in it } == 1)
    }
}
