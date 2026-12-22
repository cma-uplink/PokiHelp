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

    /** The icon and splash can never drift from the Lantern glow grids. */
    @Test fun checkedInIconMatchesTheGenerator() {
        checkGolden(
            res,
            mapOf(
                "drawable/ic_launcher_foreground.xml" to IconXml.foreground(),
                "drawable/ic_launcher_background.xml" to IconXml.background(),
                "drawable/ic_launcher_monochrome.xml" to IconXml.monochrome(),
            ),
        )
    }

    @Test fun generatedFilesNameTheRegenCommand() {
        for (xml in listOf(IconXml.foreground(), IconXml.background(), IconXml.monochrome(), IconXml.splash(), IconXml.splash(dark = true))) {
            assertTrue(xml.lines()[1], xml.lines()[1].contains("from the Lantern glow icon") && xml.lines()[1].contains("run ./gradlew testDebugUnitTest -PregenIcons to regenerate"))
        }
    }

    /** The glass and the flame, the part that says what the icon is, lie inside the 66dp circle no mask cuts. */
    @Test fun glassStaysInsideTheSafeCircle() {
        val glass = IconXml.cells(IconXml.FG)
        val far = farthest(glass, 0, 0, 36) { x, y -> IconXml.FG[y][x] in "GYCO" }
        assertTrue("farthest glass corner is ${far * IconXml.CELL}dp from the centre", far * IconXml.CELL <= 33.0)
    }

    @Test fun iconGridsCoverTheCanvas() {
        assertEquals(108, IconXml.ICON_VIEWPORT * IconXml.ICON_UNIT_DP)
        assertEquals(108, IconXml.BG.size * IconXml.CELL)
        assertTrue(listOf(IconXml.BG, IconXml.FG, IconXml.MONO).all { g -> g.size == 36 && g.all { it.length == 36 } })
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

    /** The splash lantern comes from the same grids; on a dark page its outer line turns to the light rim. */
    @Test fun checkedInSplashMatchesTheGenerator() = checkGolden(
        res, mapOf("drawable/splash_bitto.xml" to IconXml.splash(), "drawable-night/splash_bitto.xml" to IconXml.splash(dark = true)),
    )

    /** The lantern at 1.5dp per unit on the 288dp canvas, centred, inside the 192dp circle. */
    @Test fun splashStaysInsideItsCircle() {
        val unitDp = IconXml.SPLASH_DP / IconXml.SPLASH_VIEWPORT.toDouble()
        assertEquals(1.5, unitDp, 0.0)
        val art = IconXml.cells(IconXml.FG).scaled(IconXml.SPLASH_CELL)
        val (ox, oy) = IconXml.splashOrigin
        val b = art.bounds()!!
        assertEquals(IconXml.SPLASH_VIEWPORT, ox + b[0] + ox + b[2] + 1)
        assertTrue(kotlin.math.abs(IconXml.SPLASH_VIEWPORT - (oy + b[1] + oy + b[3] + 1)) <= IconXml.SPLASH_CELL)
        val far = unitDp * farthest(art, ox, oy, IconXml.SPLASH_VIEWPORT) { _, _ -> true }
        assertTrue("farthest lantern corner is ${far}dp from the centre", far <= 96.0)
    }
}
