package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Tools row at the phone sizes the app supports, with the labels measured in the phone's body face. */
class HomeToolsTest {
    @Test fun fourToolsWithShortLabelsAndFullSpokenNames() {
        // Calc is in the nav bar and All tools is the Tools header, so neither is a tile.
        assertEquals(listOf("Stat tiers", "Type chart", "Counters", "Tracker"), HOME_TOOLS.map { it.label })
        assertEquals(listOf("Stat tiers", "Type chart", "Counters", "Battle tracker"), HOME_TOOLS.map { it.spoken })
        assertEquals(4, HOME_TOOLS.map { it.route }.toSet().size)
        assertTrue(Routes.CALC !in HOME_TOOLS.map { it.route } && Routes.PRO !in HOME_TOOLS.map { it.route })
    }

    @Test fun anEqualGridOfFourOrTwoByTwoAndEveryToolShows() {
        // The tiles draw body 600 (13sp since the type scale pass), whole, on one line: four equal columns, or two rows of two.
        fun labels(scale: Float) = HOME_TOOLS.map { AppFonts.roboto(it.label, PokiTypography.Default.body.fontSize.value, scale) }
        assertEquals(4, homeToolColumns(labels(1f), 411f - 32f))
        assertEquals(4, homeToolColumns(labels(1f), 360f - 32f))
        assertEquals(2, homeToolColumns(labels(1.3f), 360f - 32f))
        assertEquals(2, homeToolColumns(labels(1.3f), 320f - 20f))
        // The rule itself: the widest tile within an equal share of the row, gaps counted.
        val quarter = 4 * toolTileDp(40f) + 3 * TOOL_GAP_DP
        assertEquals(4, homeToolColumns(List(4) { 40f }, quarter))
        assertEquals(2, homeToolColumns(List(4) { 40f }, quarter - 1f))
        assertEquals(1, homeToolColumns(List(4) { 40f }, toolTileDp(40f) + 1f))
    }

    @Test fun navLabelStepPicksFirstFitOrSmallest() {
        assertEquals(1, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 70))
        assertEquals(2, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 10))
    }
}
