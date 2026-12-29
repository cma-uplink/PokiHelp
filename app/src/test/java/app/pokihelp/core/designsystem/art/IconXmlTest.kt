package app.pokihelp.core.designsystem.art

import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconXmlTest {
    private val res = File("src/main/res")

    /** Farthest corner of any cell that [take] accepts from the ball's middle, in cells. */
    private fun farthest(take: (x: Int, y: Int) -> Boolean): Double {
        val c = DataOrbIcon.SIZE / 2.0
        var far = 0.0
        for (y in 0 until DataOrbIcon.SIZE) for (x in 0 until DataOrbIcon.SIZE) if (take(x, y)) for (dx in 0..1) for (dy in 0..1) far = maxOf(far, hypot(x + dx - c, y + dy - c))
        return far
    }

    /** An ink cell well inside the ball belongs to a digit, not to the edge. */
    private fun digit(x: Int, y: Int) = IconXml.FG[y][x] == 'o' && x in 12..36 && y in 10..37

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
        val icon = listOf(IconXml.foreground(), IconXml.background(), IconXml.monochrome(), IconXml.splash())
        for (xml in icon) assertEquals(IconXml.header("the Data orb icon"), xml.lines()[1].removePrefix("<!-- ").removeSuffix(" -->"))
        assertTrue("from the Data orb mark" in IconXml.statusMark().lines()[1])
        assertTrue(IconXml.header("x").contains("run ./gradlew testDebugUnitTest -PregenIcons to regenerate"))
    }

    /** The ball fills the 72dp a launcher shows and the digits, the part that must be read, lie inside the 66dp circle no mask cuts. */
    @Test fun ballFillsTheIconAndDigitsStayInTheSafeCircle() {
        val dp = IconXml.ICON_DP / IconXml.ICON_VIEWPORT.toDouble()
        assertEquals(72.0, DataOrbIcon.SIZE * dp, 0.01)
        assertTrue(farthest { x, y -> IconXml.FG[y][x] != '.' } * dp <= 36.0)
        val far = farthest(::digit) * dp
        assertTrue("farthest digit corner is ${far}dp from the centre", far in 10.0..33.0)
    }

    /** Never a Poke Ball: no seam runs far across the ball, none comes near its middle, and no colour is red. */
    @Test fun neverReadsAsAPokeBall() {
        for ((y, row) in IconXml.FG.withIndex()) {
            val ball = row.trim('.').length
            if (ball < 10) continue
            val longest = row.split(Regex("[^${DataOrbIcon.SEAMS}]")).maxOf { it.length }
            assertTrue("row $y has a seam $longest cells long across a $ball-cell ball", longest * 4 < ball)
            row.forEachIndexed { x, c -> if (c in DataOrbIcon.SEAMS) assertTrue("seam at ($x, $y)", hypot(x + 0.5 - 24, y + 0.5 - 24) > 12) }
        }
        for ((key, argb) in DataOrbIcon.PALETTE) {
            val red = argb shr 16 and 0xFF; val green = argb shr 8 and 0xFF
            assertTrue("'$key' is red", red - green < 90)
        }
    }

    /** The themed layer is one shape: the ball with exactly its digits and the seams' dark green cut out. */
    @Test fun themedIconIsTheBallWithSeamsAndDigitsCutOut() {
        for (y in 0 until DataOrbIcon.SIZE) for (x in 0 until DataOrbIcon.SIZE) {
            val c = IconXml.FG[y][x]
            assertEquals("cell ($x, $y)", if (c == '.' || c == 's' || digit(x, y)) '.' else 'M', IconXml.MONO[y][x])
        }
        assertEquals(1, IconXml.monochrome().lines().count { "fillColor" in it })
    }

    @Test fun iconGridsAreWhole() {
        assertTrue(listOf(IconXml.FG, IconXml.MONO).all { g -> g.size == DataOrbIcon.SIZE && g.all { it.length == DataOrbIcon.SIZE } })
        assertTrue(IconXml.FG.all { row -> row.all { it == '.' || it in DataOrbIcon.PALETTE } })
        assertTrue(IconXml.FG.sumOf { row -> row.count { it in DataOrbIcon.GOLD } } > 1000)
        assertTrue("android:fillColor=\"#1A1D40\"" in IconXml.background())
    }

    /** The share cards' copy is the visible 72dp: the background at a corner, the light gold on the ball. */
    @Test fun shareCardPictureIsTheVisibleIcon() {
        val px = DataOrbIcon.pixels
        assertEquals(DataOrbIcon.SIZE * DataOrbIcon.SIZE, px.size)
        assertEquals(DataOrbIcon.BACKGROUND, px[0])
        val (x, y) = IconXml.FG.withIndex().firstNotNullOf { (y, row) -> row.indexOf('i').takeIf { it >= 0 }?.let { it to y } }
        assertEquals(DataOrbIcon.PALETTE.getValue('i'), px[y * DataOrbIcon.SIZE + x])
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

    /** H9a: the splash is the app icon's own ball, with its seams and digits. */
    @Test fun checkedInSplashMatchesTheGenerator() = checkGolden(res, mapOf("drawable/splash_orb.xml" to IconXml.splash()))

    /** 128dp in the middle of the 288dp canvas, inside the 192dp circle, whole and alone. */
    @Test fun splashOrbIsCentredInsideItsCircle() {
        val dp = IconXml.SPLASH_DP / IconXml.SPLASH_VIEWPORT.toDouble()
        assertEquals(128.0, DataOrbIcon.SIZE * dp, 0.01)
        assertEquals(IconXml.SPLASH_VIEWPORT, 2 * IconXml.SPLASH_ORIGIN + DataOrbIcon.SIZE)
        assertTrue(farthest { x, y -> IconXml.FG[y][x] != '.' } * dp <= 96.0)
    }

    /** The status-bar mark: 24dp, white, with a clear 1dp edge. */
    @Test fun statusMarkIsWhiteAndPadded() {
        assertTrue(IconXml.STAT.size == IconXml.STAT_DP && IconXml.STAT.all { it.length == IconXml.STAT_DP })
        val b = IconXml.cells(IconXml.STAT, mapOf('M' to -1)).bounds()!!
        assertTrue(b.joinToString(), b.all { it in 1..IconXml.STAT_DP - 2 })
        assertTrue(IconXml.statusMark().contains("android:fillColor=\"#FFFFFF\"") && IconXml.statusMark().lines().count { "fillColor" in it } == 1)
    }
}
