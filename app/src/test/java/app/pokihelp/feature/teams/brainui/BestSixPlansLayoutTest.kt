package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PlanReadiness
import app.pokihelp.core.domain.brain.ReadyLevel
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.core.domain.brain.Tone
import org.junit.Assert.assertEquals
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

    @Test fun theSixSitInThreesOrPairsWithLargeText() {
        assertEquals(3, sixColumns(370f, 1.0f))
        assertEquals(3, sixColumns(310f, 1.0f))
        assertEquals(2, sixColumns(284f, 1.3f))
    }

    @Test fun theOverallSixSayWhyFromTheirScore() {
        val why = overallWhy(BrainFixtures.brain().score(BrainFixtures.sun))
        val threats = BrainFixtures.brain().score(BrainFixtures.sun).parts.first { it.part == Part.THREATS }.reasons
        assertEquals("They have an answer to ${threats.count { !it.key.endsWith(":0") }} of the ${threats.size} top threats.", why[0].text)
        assertEquals(listOf("why:threats", "why:coverage", "why:support"), why.map { it.key })
    }

    @Test fun swapLine() {
        assertEquals("In: Hatterene. Out: Garchomp, Rillaboom.", swapLine(listOf("Hatterene"), listOf("Garchomp", "Rillaboom")))
        assertEquals("The same six Pokémon, judged and built for this plan.", swapLine(emptyList(), emptyList()))
    }
}
