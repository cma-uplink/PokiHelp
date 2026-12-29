package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.anchorBrief
import app.pokihelp.core.domain.brain.loses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the guided steps and Build around say, checked against the engine's own duels. */
class GuidedStepContentTest {
    private val brain by lazy { MetaBrainFixture.brain }
    private val g by lazy { GuidedBuild(brain) }
    private fun team(id: String, vararg more: TeamSlot) = (listOf(g.anchorSlot(id)!!) + more + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

    @Test fun koWordsFollowTheRolls() {
        assertEquals("OHKO", koWordOf(1, 100.0)?.first)
        assertEquals("a higher roll only", "Can OHKO", koWordOf(1, 92.0)?.first)
        assertEquals("2HKO", koWordOf(2, 60.0)?.first)
        assertEquals("4HKO", koWordOf(4, 26.0)?.first)
        assertNull(koWordOf(null, 3.0))
    }

    @Test fun theHeadlineCountsTheRowsUnderIt() {
        val c = guidedStepContent(g, GuidedStep.COVERS, team("garchomp"))
        assertEquals("Beats ${c.foes.size} of the top ${brain.threats.size}", c.headline)
        assertTrue(c.foes.isNotEmpty())
        assertTrue(c.foes.all { it.low <= it.top })
    }

    @Test fun modeOffersTheOtherPlanOnlyWithoutASetter() {
        val slow = team("cameruptmega")
        val lanes = guidedStepContent(g, GuidedStep.MODE, slow).lanes
        assertEquals("Sets Trick Room", lanes[0].title)
        assertTrue("the others are setters of Trick Room", lanes[0].picks.all { "trickroom" in it.candidate.slot.moves })
        lanes.firstOrNull { it.title == "Fast instead" }?.let { l -> assertTrue(l.picks.isNotEmpty() && l.picks.none { "trickroom" in it.candidate.slot.moves }) }
        val set = guidedStepContent(g, GuidedStep.MODE, team("cameruptmega", lanes[0].picks.first().candidate.slot)).lanes
        assertTrue("its setter is in: no second plan", set.none { it.title == "Fast instead" })
    }

    @Test fun aLoopPartnerStandsInOneLaneOnly() {
        val lanes = guidedStepContent(g, GuidedStep.WEAK, team("garchomp")).lanes
        assertEquals(GuidedLane.PULL_AWAY.label, lanes[0].title)
        val switch = lanes.filter { it.lane == GuidedLane.SWITCH_IN }.flatMap { it.picks }.map { it.candidate.speciesId }
        assertEquals(switch.distinct(), switch)
        assertTrue(lanes.all { it.picks.isNotEmpty() || it.note != null })
    }

    @Test fun theBriefNamesFoesThatWinTheDuel() {
        for (id in listOf("kingambit", "garchomp", "cameruptmega")) {
            val brief = anchorBrief(brain, id)!!
            val m = brain.member(brief.slot)!!
            assertTrue(id, brief.beatenBy.size <= 3)
            brief.beatenBy.forEach { t ->
                val k = brain.threats.indexOfFirst { it.slot == t.foe.slot }
                assertTrue("${t.foe.name} beats $id", loses(m.cells[k]) || loses(m.cellsTr[k]))
            }
            assertTrue(id, brief.needs.isNotEmpty() && brief.needs.all { it.why.isNotBlank() })
        }
        assertNull(anchorBrief(brain, "gonemon"))
        val sweep = anchorBrief(brain, "kingambit", AnchorRole.SWEEP)!!
        assertTrue("the role's own set", "swordsdance" in sweep.slot.moves)
    }

    @Test fun theListPutsTheUsedOnesFirstAndLiveRanksShowNoShare() {
        val usage = app.pokihelp.boards.TeamFixtures.usage
        val rows = choiceRows(brain.data, BestUsage(usage.doubles, usage.label))
        val ranked = rows.takeWhile { it.rank != null }
        assertTrue(ranked.size > 20)
        assertEquals(ranked.map { it.rank!! }.sorted(), ranked.map { it.rank!! })
        assertTrue(ranked.all { it.share != null })
        assertTrue(rows.drop(ranked.size).all { it.rank == null && it.share == null })
        assertEquals("nobody twice", rows.size, rows.distinctBy { it.species.id }.size)
        assertTrue("live data only ranks", choiceRows(brain.data, BestUsage(usage.doubles, "live", updated = "now")).all { it.share == null })
        assertEquals(listOf("garchomp"), filterChoices(rows, "garchomp", emptySet()).filter { !it.species.isMega }.map { it.species.id })
        assertTrue(filterChoices(rows, "", setOf("Water", "Ghost")).let { r -> r.isNotEmpty() && r.all { it.species.types.containsAll(listOf("Water", "Ghost")) } })
    }
}
