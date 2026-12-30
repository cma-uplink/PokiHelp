package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec §4: the window and splash colours equal the page colour in each theme, so the first frame does not flash. */
class WindowColorsTest {
    private val res = File("src/main/res")

    private fun windowColor(path: String): Color {
        val xml = File(res, path).readText()
        val hex = Regex("""<color name="window_background">#([0-9A-Fa-f]{6})</color>""").find(xml)?.groupValues?.get(1)
            ?: error("no window_background in $path")
        return Color(0xFF000000 or hex.toLong(16))
    }

    @Test fun lightWindowIsTheCreamPage() = assertEquals(PokiLightColors.background, windowColor("values/colors.xml"))

    @Test fun darkWindowIsTheInkPage() = assertEquals(PokiDarkColors.background, windowColor("values-night/colors.xml"))

    @Test fun themesReadTheColourResource() {
        val base = File(res, "values/themes.xml").readText()
        assertTrue(base.contains("<item name=\"android:windowBackground\">@drawable/splash_background</item>"))
        assertFalse("no hard-coded window colour", Regex("""windowBackground">#""").containsMatchIn(base))
        val v31 = File(res, "values-v31/themes.xml").readText()
        assertTrue(v31.contains("<item name=\"android:windowBackground\">@color/window_background</item>"))
        assertTrue(v31.contains("<item name=\"android:windowSplashScreenBackground\">@color/window_background</item>"))
        assertTrue(v31.contains("<item name=\"android:windowSplashScreenAnimatedIcon\">@drawable/splash_crest</item>"))
        // Night outranks -v31 in resource matching: a night theme file would hide the splash attributes in dark mode.
        assertFalse(File(res, "values-night/themes.xml").exists())
    }

    @Test fun preAndroid12SplashIsThePageWithTheOrbCentred() {
        val xml = File(res, "drawable/splash_background.xml").readText()
        assertTrue(xml.contains("<item android:drawable=\"@color/window_background\" />"))
        assertTrue(xml.contains("<item android:drawable=\"@drawable/splash_crest\" android:gravity=\"center\" />"))
    }
}
