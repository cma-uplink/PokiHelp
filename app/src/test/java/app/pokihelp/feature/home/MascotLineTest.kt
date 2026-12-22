package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.designsystem.mascot.MascotSpotSize
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotLineTest {
    @Test fun lineIsGoneUnderOffAndInPro() {
        assertFalse(mascotLineShown(MascotSetting.OFF, pro = false)); assertFalse(mascotLineShown(MascotSetting.LIVELY, pro = true))
        assertFalse(mascotLineShown(MascotSetting.QUIET, pro = true))
    }
    @Test fun quietKeepsTheLineWithTheMascotAlone() { assertTrue(mascotLineShown(MascotSetting.QUIET, pro = false)); assertTrue(mascotLineShown(MascotSetting.LIVELY, pro = false)) }
    @Test fun lineIsAtLeastTheSpot() = assertEquals(MascotSpotSize, MASCOT_LINE_MIN)
    @Test fun lineHeightIsAMinimum() {
        val src = File("src/main/java/app/pokihelp/feature/home/HomeMascotLine.kt").readText()
        assertTrue("heightIn(min = MASCOT_LINE_MIN)" in src); assertFalse(".height(MASCOT_LINE_MIN)" in src)
    }
}
