package app.pokihelp.core.designsystem.art

import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconXmlTest {
    private val res = File("src/main/res")

    /** Farthest corner of any opaque Bitto pixel from the canvas centre, in dp, at [origin] units of [unitDp] on [viewport]. */
    private fun farthestCornerDp(origin: Int, unitDp: Int, viewport: Int): Double {
        val c = viewport / 2.0
        var far = 0.0
        BittoHd.idleRows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                if (ch != '.') for (dx in 0..1) for (dy in 0..1) {
                    far = maxOf(far, hypot(origin + x + dx - c, origin + y + dy - c) * unitDp)
                }
            }
        }
        return far
    }

    @Test fun idleGridIs24x24AndDrawsTheSprite() {
        assertEquals(24, Bitto.idleRows.size)
        assertTrue(Bitto.idleRows.all { it.length == 24 })
        assertEquals(24f, Bitto.idle.viewportWidth, 0f)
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
            assertTrue(xml.lines()[1], xml.lines()[1].contains("from BittoHd.idle") && xml.lines()[1].contains("run ./gradlew testDebugUnitTest -PregenIcons to regenerate"))
        }
        assertTrue(IconXml.background().lines()[1].contains("delete this file and run the unit tests to regenerate"))
    }

    /** Spec §3: every opaque pixel lies inside the 66dp safe circle of the 108dp canvas. */
    @Test fun foregroundStaysInsideTheSafeCircle() {
        val far = farthestCornerDp(IconXml.ICON_ORIGIN, IconXml.ICON_UNIT_DP, IconXml.ICON_VIEWPORT)
        assertTrue("farthest Bitto corner is ${far}dp from the centre", far <= 33.0)
    }

    @Test fun hdIdleGridIs48x48() {
        assertEquals(48, BittoHd.idleRows.size)
        assertTrue(BittoHd.idleRows.all { it.length == 48 })
        assertEquals(48f, BittoHd.idle.viewportWidth, 0f)
    }

    /** Spec ruling 8: 1dp per art pixel, so Bitto stays 48dp on the 108dp canvas. */
    @Test fun bittoIsCentredAtOneDpPerPixel() {
        assertEquals(30, IconXml.ICON_ORIGIN) // (108dp - 48dp) / 2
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

    /** Spec ruling 8: Bitto at 2dp per pixel (96dp) on the 288dp canvas, inside the 192dp circle. */
    @Test fun splashStaysInsideItsCircle() {
        assertEquals(288, IconXml.SPLASH_VIEWPORT * IconXml.SPLASH_UNIT_DP)
        assertEquals(96, BittoHd.SIZE * IconXml.SPLASH_UNIT_DP)
        val far = farthestCornerDp(IconXml.SPLASH_ORIGIN, IconXml.SPLASH_UNIT_DP, IconXml.SPLASH_VIEWPORT)
        assertTrue("farthest Bitto corner is ${far}dp from the centre", far <= 96.0)
    }
}
