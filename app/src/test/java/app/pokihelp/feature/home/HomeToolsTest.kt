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

    @Test fun oneRowShowsWholeLabelsOrFewerTiles() {
        // The tiles draw body 600 (13sp since the type scale pass), whole, on one line: a tile that doesn't fit is left out.
        fun labels(scale: Float) = HOME_TOOLS.map { AppFonts.roboto(it.label, PokiTypography.Default.body.fontSize.value, scale) }
        assertEquals(4, homeToolsThatFit(labels(1f), 411f - 32f))
        assertEquals(4, homeToolsThatFit(labels(1f), 360f - 32f))
        assertEquals(3, homeToolsThatFit(labels(1.3f), 360f - 32f))
        assertEquals(3, homeToolsThatFit(labels(1.3f), 320f - 20f))
        // The fitting rule itself: every whole tile and its gaps within the row.
        assertEquals(2, homeToolsThatFit(listOf(40f, 40f, 40f), 2 * toolTileDp(40f) + 2 * TOOL_GAP_DP))
        assertEquals(3, homeToolsThatFit(listOf(40f, 40f, 40f), 3 * toolTileDp(40f) + 2 * TOOL_GAP_DP))
    }

    @Test fun navLabelStepPicksFirstFitOrSmallest() {
        assertEquals(1, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 70))
        assertEquals(2, app.pokihelp.core.designsystem.components.navLabelStep(listOf(90, 70, 50), 10))
    }
}
