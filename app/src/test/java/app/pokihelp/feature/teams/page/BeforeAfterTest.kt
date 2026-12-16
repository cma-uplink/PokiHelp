package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeforeAfterTest {
    private val brain = BrainFactory.create(BrainContext(RealData.data, true, emptyList(), emptyList()))
    private val foes = Foes.Top(listOf("sneasler", "dragonite", "kingambit"))
    private fun fresh(slots: List<TeamSlot>) = settledAnalysis(pageInput(slots, brain = brain, foes = foes))

    /** No Fake Out left: Incineroar and Rillaboom both lose it. */
    private val noFakeOut = handTeamWith(1) { it.copy(moves = listOf("protect", "flareblitz", "darkestlariat", "partingshot")) }
        .mapIndexed { i, s -> if (i == 5) s.copy(moves = listOf("grassyglide", "woodhammer", "uturn", "protect")) else s }

    @Test fun losingAJobAndAWeaknessReadAsTheTabsSayThem() {
        val lost = compareAnalyses(fresh(handTeam), fresh(noFakeOut))
        assertTrue(lost.any { it.text == "Lost Fake Out" && !it.good })
        val gone = compareAnalyses(fresh(handTeam), fresh(handTeamWith(3) { TeamSlot() })) // no Kingambit: one less ×4 Fighting weakness
        assertTrue(gone.any { it.text == "Fighting: 2 weak to 1 weak" && it.good })
        assertTrue(compareAnalyses(fresh(handTeam), fresh(handTeam)).isEmpty())
    }

    /** The strip's lines are exactly the difference of two fresh analyses. */
    @Test fun theStripMatchesTwoFreshAnalyses() {
        val strip = BeforeAfter()
        assertNull(strip.next(fresh(handTeam))) // the first answer only sets the "before"
        assertEquals(stripLines(compareAnalyses(fresh(handTeam), fresh(noFakeOut))), strip.next(fresh(noFakeOut)))
        assertNull(strip.next(fresh(noFakeOut))) // same slots: a new foe list or format says nothing
        val half = fresh(handTeam).copy(pending = setOf(TeamTab.THREATS))
        assertNull(strip.next(half)) // not all worked out yet
    }

    @Test fun aWorseLineIsNeverHiddenByBetterOnes() {
        val c = listOf(Change("a", "A", true, 6), Change("b", "B", true, 5), Change("c", "C", true, 4), Change("d", "D", false, 1))
        assertEquals(listOf("A", "B", "D"), stripLines(c).map { it.text })
        assertEquals(listOf("A", "B"), stripLines(c.take(2)).map { it.text })
    }
}
