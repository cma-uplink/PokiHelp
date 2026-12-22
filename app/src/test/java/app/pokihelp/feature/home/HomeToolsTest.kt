package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.AppFonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Tools tiles at the phone sizes the app supports, with the labels measured in the app's own pixel font. */
class HomeToolsTest {
    @Test fun sixToolsWithShortLabelsAndFullSpokenNames() {
        assertEquals(listOf("Calc", "Stat tiers", "Type chart", "Tracker", "Counters", "All tools"), HOME_TOOLS.map { it.label })
        assertEquals(listOf("Damage calc", "Stat tiers", "Type chart", "Battle tracker", "Counters", "All tools"), HOME_TOOLS.map { it.spoken })
        assertEquals(6, HOME_TOOLS.map { it.route }.toSet().size)
    }

    @Test fun threeColumnsOnlyWhenEveryLabelFitsOneLine() {
        fun widest(scale: Float) = HOME_TOOLS.maxOf { AppFonts.roboto(it.label, 14f, scale) }
        assertEquals(3, homeToolColumns(411f - 32f, widest(1f)))   // measured ~70 of 73 dp: the design's three columns
        assertEquals(2, homeToolColumns(360f - 32f, widest(1f)))
        assertEquals(2, homeToolColumns(411f - 32f, widest(1.3f)))
        // Two columns on the smallest phone at 1.3x still hold every whole label on one line.
        assertTrue(widest(1.3f) <= (320f - 20f - TOOL_GAP_DP) / 2 - TOOL_CHROME_DP)
    }

    @Test fun navLabelStepPicksFirstFitOrSmallest() {
        assertEquals(1, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 70))
        assertEquals(2, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 10))
    }
}
