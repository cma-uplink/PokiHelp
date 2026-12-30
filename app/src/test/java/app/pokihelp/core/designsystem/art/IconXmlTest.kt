package app.pokihelp.core.designsystem.art

import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconXmlTest {
    private val res = File("src/main/res")

    /** Farthest corner of any cell that [take] accepts from the crest's middle, in cells. */
    private fun farthest(take: (x: Int, y: Int) -> Boolean): Double {
        val c = CrestIcon.SIZE / 2.0
        var far = 0.0
        for (y in 0 until CrestIcon.SIZE) for (x in 0 until CrestIcon.SIZE) if (take(x, y)) for (dx in 0..1) for (dy in 0..1) far = maxOf(far, hypot(x + dx - c, y + dy - c))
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
        val icon = listOf(IconXml.foreground(), IconXml.background(), IconXml.monochrome(), IconXml.splash())
        for (xml in icon) assertEquals(IconXml.header("the crest icon"), xml.lines()[1].removePrefix("<!-- ").removeSuffix(" -->"))
        assertTrue("from the shield mark" in IconXml.statusMark().lines()[1])
        assertTrue(IconXml.header("x").contains("run ./gradlew testDebugUnitTest -PregenIcons to regenerate"))
    }

    /** All of the crest lies inside the 66dp circle no mask cuts, the swords' ends included. */
    @Test fun crestStandsInsideTheSafeCircle() {
        val dp = IconXml.ICON_DP / IconXml.ICON_VIEWPORT.toDouble()
        assertEquals(54.0, CrestIcon.SIZE * dp, 0.01)
        val far = farthest { x, y -> IconXml.FG[y][x] != '.' } * dp
        assertTrue("farthest corner is ${far}dp from the centre", far in 25.0..34.0)
    }

    /** The left and the right half have one outline, so the crest stands straight. */
    @Test fun crestIsSymmetric() {
        for ((y, row) in IconXml.FG.withIndex()) assertEquals("row $y", row.map { it == '.' }, row.reversed().map { it == '.' })
    }

    /** The themed layer is one colour with the number cut out. */
    @Test fun themedIconHasTheNumberCutOut() {
        for (y in 0 until CrestIcon.SIZE) for (x in 0 until CrestIcon.SIZE) {
            if (IconXml.FG[y][x] == '.' || IconXml.FG[y][x] in CrestIcon.DIGITS) assertEquals("cell ($x, $y)", '.', IconXml.MONO[y][x])
        }
        assertEquals(1, IconXml.monochrome().lines().count { "fillColor" in it })
    }

    @Test fun iconGridsAreWhole() {
        assertTrue(listOf(IconXml.FG, IconXml.MONO).all { g -> g.size == CrestIcon.SIZE && g.all { it.length == CrestIcon.SIZE } })
        assertTrue(IconXml.FG.all { row -> row.all { it == '.' || it in CrestIcon.PALETTE } })
        assertTrue(CrestIcon.CODE.size == CrestIcon.GROUND && CrestIcon.CODE.all { row -> row.length == CrestIcon.GROUND && row.all { it == '.' || it in CrestIcon.CODE_PALETTE } })
        assertTrue("android:fillColor=\"#14202E\"" in IconXml.background())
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

    /** H9a: the splash is the app icon's own crest. */
    @Test fun checkedInSplashMatchesTheGenerator() = checkGolden(res, mapOf("drawable/splash_crest.xml" to IconXml.splash()))

    /** 128dp in the middle of the 288dp canvas, inside the 192dp circle, whole and alone. */
    @Test fun splashCrestIsCentredInsideItsCircle() {
        val dp = IconXml.SPLASH_DP / IconXml.SPLASH_VIEWPORT.toDouble()
        assertEquals(128.0, CrestIcon.SIZE * dp, 0.01)
        assertEquals(IconXml.SPLASH_VIEWPORT, 2 * IconXml.SPLASH_ORIGIN + CrestIcon.SIZE)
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
