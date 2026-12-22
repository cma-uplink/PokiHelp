package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Tools tiles at the phone sizes the app supports, with the labels measured in the label role's own face. */
class HomeToolsTest {
    private fun room(screen: Float, pad: Float) = (screen - 2 * pad - 16) / 3 - 12
    private fun widest(labels: List<String>, sp: Float, scale: Float) = labels.maxOf { AppFonts.labelFace(it, sp, minOf(scale, ChromeMaxFontScale)) }

    @Test fun twoRowsOfThreeThatOpenDifferentScreens() {
        assertEquals(listOf("Calc", "Stat tiers", "Type chart", "Battle tracker", "Counters", "All tools"), HOME_TOOLS.map { it.label })
        assertEquals(6, HOME_TOOLS.map { it.route }.toSet().size)
    }

    @Test fun aWholeWordFitsEveryTile() {
        for ((screen, pad, scale) in listOf(Triple(320f, 10f, 1.3f), Triple(320f, 10f, 2f), Triple(360f, 16f, 1f), Triple(411f, 16f, 1f))) {
            val w = widest(HOME_TOOLS.map { it.short }, 11f, scale)
            assertTrue("$w of ${room(screen, pad)} at $screen x$scale", w <= room(screen, pad))
        }
    }

    @Test fun navLabelStepPicksFirstFitOrSmallest() {
        assertEquals(1, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 70))
        assertEquals(2, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 10))
    }
}
