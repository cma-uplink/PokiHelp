package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.domain.brain.PlanReadiness
import app.pokihelp.core.domain.brain.ReadyLevel
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.core.domain.brain.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BestSixPlansLayoutTest {
    @Test fun twoColumnsFrom360dpOneAt320dpOrLargeText() {
        assertEquals(1, planColumns(320f, 1.3f))
        assertEquals(1, planColumns(320f, 1.0f))
        assertEquals(2, planColumns(360f, 1.0f))
        assertEquals(2, planColumns(411f, 1.0f))
        assertEquals(2, planColumns(411f, 1.3f))
        assertEquals(1, planColumns(360f, 1.3f)) // 277dp of 1.0 text: too tight for two cards
    }

    @Test fun readinessReadsAsAToneAndEveryPlanHasAnIconAndHeading() {
        assertEquals(Tone.GOOD, readinessReason(PlanReadiness(ReadyLevel.READY, "Ready: x")).tone)
        assertEquals(Tone.WARN, readinessReason(PlanReadiness(ReadyLevel.NO_SETTER, "No setter yet: x")).tone)
        assertEquals(TeamPlan.entries.size, TeamPlan.entries.map(::planIcon).distinct().size)
        assertEquals("Trick Room team", planHeading(TeamPlan.TRICK_ROOM, null))
        assertEquals("Built around Garchomp", planHeading(TeamPlan.AROUND, "Garchomp"))
        assertEquals("Best overall", planHeading(TeamPlan.OVERALL, null))
    }

    @Test fun swapLine() {
        assertEquals("In: Hatterene. Out: Garchomp, Rillaboom.", swapLine(listOf("Hatterene"), listOf("Garchomp", "Rillaboom")))
        assertNull(swapLine(emptyList(), emptyList()))
    }
}
