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

    /** The icon can never drift from the in-app Bitto (spec §3); the background is never regenerated, so it stays byte-identical. */
    @Test fun checkedInIconMatchesTheGenerator() {
        checkGolden(
            res,
            mapOf(
                "drawable/ic_launcher_foreground.xml" to IconXml.foreground(),
                "drawable/ic_launcher_monochrome.xml" to IconXml.monochrome(),
            ),
        )
        checkGolden(res, mapOf("drawable/ic_launcher_background.xml" to IconXml.background()), regen = false)
    }

    /** The Bitto files name the command that regenerates them; the background keeps its byte-identical header. */
    @Test fun generatedFilesNameTheRegenCommand() {
        for (xml in listOf(IconXml.foreground(), IconXml.monochrome(), IconXml.splash())) {
            assertTrue(xml.lines()[1], xml.lines()[1].contains("from Bitto's parts") && xml.lines()[1].contains("run ./gradlew testDebugUnitTest -PregenIcons to regenerate"))
        }
        assertTrue(IconXml.background().lines()[1].contains("delete this file and run the unit tests to regenerate"))
    }

    /** The head with its antenna (everything above the shoulders) and the 14 lie inside the 66dp circle no mask cuts. */
    @Test fun headAndFourteenStayInsideTheSafeCircle() {
        for ((name, px) in listOf("colour" to IconXml.icon, "themed" to IconXml.mono)) {
            val far = farthest(px, IconXml.ICON_X, IconXml.ICON_Y, IconXml.ICON_VIEWPORT) { x, y -> y < 45 || (x in 38..55 && y in 55..66) }
            assertTrue("$name: farthest corner is ${far}dp from the centre", far <= 33.0)
        }
    }

    @Test fun iconGridsCoverTheCanvas() {
        assertEquals(108, IconXml.ICON_VIEWPORT * IconXml.ICON_UNIT_DP)
        assertEquals(108, IconXml.BG_VIEWPORT * IconXml.BG_UNIT_DP) // the background keeps its own 54-unit grid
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

    /** Spec §4: the splash Bitto comes from the same generator. */
    @Test fun checkedInSplashMatchesTheGenerator() = checkGolden(res, mapOf("drawable/splash_bitto.xml" to IconXml.splash()))

    /** Bitto at 1.5dp per pixel (144dp) on the 288dp canvas, inside the 192dp circle. */
    @Test fun splashStaysInsideItsCircle() {
        val unitDp = IconXml.SPLASH_DP / IconXml.SPLASH_VIEWPORT.toDouble()
        assertEquals(1.5, unitDp, 0.0)
        val far = unitDp * farthest(IconXml.splashArt, IconXml.SPLASH_ORIGIN, IconXml.SPLASH_ORIGIN, IconXml.SPLASH_VIEWPORT) { _, _ -> true }
        assertTrue("farthest Bitto corner is ${far}dp from the centre", far <= 96.0)
    }
}
