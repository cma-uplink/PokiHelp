package app.pokihelp.feature.promode

import app.pokihelp.core.designsystem.ProDense
import app.pokihelp.core.designsystem.StandardDense
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProSwitchBarTest {
    @Test fun calcAndTiersAlwaysTrackerOnlyWhenReady() {
        assertEquals(listOf("Calc", "Tiers"), proSwitchTools(trackerReady = false).map { it.label })
        assertEquals(listOf("Calc", "Tiers", "Tracker"), proSwitchTools(trackerReady = true).map { it.label })
    }

    @Test fun eachToolGoesToItsRoute() {
        val tools = proSwitchTools(trackerReady = true)
        assertEquals(listOf(Routes.CALC, Routes.SPEED, Routes.tracker()), tools.map { it.route })
        assertEquals("tracker", Routes.tracker()) // a plain path: the shell's navigate matches the tracker's optional team
    }

    @Test fun currentRouteSelectsItsSegment() {
        val tools = proSwitchTools(trackerReady = true)
        assertEquals(0, proSwitchIndex(Routes.CALC, tools))
        assertEquals(1, proSwitchIndex(Routes.SPEED, tools))
        assertEquals(2, proSwitchIndex(Routes.TRACKER, tools)) // the tracker passes its route pattern
        assertEquals(2, proSwitchIndex(Routes.tracker("t1"), tools))
        assertEquals(-1, proSwitchIndex(Routes.TRACKER, proSwitchTools(trackerReady = false)))
        assertEquals(-1, proSwitchIndex(Routes.TEAMS, tools))
    }

    @Test fun proTokensTightenSpacingButKeepTouchTargets() {
        assertEquals(48f, ProDense.rowMin.value)
        assertEquals(StandardDense.rowMin, ProDense.rowMin)
        assertEquals(48f, ProDense.spriteRowMin.value) // spec 8.10: tiers rows at 48dp with 32dp sprites
        assertEquals(32f, ProDense.listSprite.value)
        assertTrue(ProDense.cardPad < StandardDense.cardPad && ProDense.cardGap < StandardDense.cardGap)
    }
}
