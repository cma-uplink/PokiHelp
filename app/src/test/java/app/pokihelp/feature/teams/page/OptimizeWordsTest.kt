package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.core.domain.pro.prep.AutoRole
import app.pokihelp.core.domain.pro.prep.FoeRow
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Optimize vs meta's words: the role button, how many hits a range takes, and the costs. */
class OptimizeWordsTest {
    @Test fun theRoleButtonNamesAutosPick() {
        val auto = AutoRole(SpreadRole.SUPPORT, "sets Tailwind")
        assertEquals("Auto: Support", roleWords(RoleChoice.AUTO, auto))
        assertEquals("Hyper offense", roleWords(RoleChoice.OFFENSE, auto))
    }

    @Test fun hitsComeFromTheRange() {
        assertEquals("OHKO" to KoBand.OHKO, hitsWord(176.0, 209.0))
        assertEquals("1–2 hits" to KoBand.OHKO, hitsWord(98.0, 116.0))
        assertEquals("2HKO" to KoBand.TWO_HKO, hitsWord(51.0, 60.0))
        assertEquals("2–3 hits" to KoBand.TWO_HKO, hitsWord(47.0, 56.0))
        assertEquals("3 hits" to KoBand.THREE_PLUS, hitsWord(34.0, 40.0))
        assertEquals("5+ hits" to KoBand.THREE_PLUS, hitsWord(4.0, 6.0))
        assertEquals("No effect" to KoBand.SURVIVES, hitsWord(0.0, 0.0))
        assertEquals("3 hits" to KoBand.THREE_PLUS, hitsWord(51.0, 60.0, atLeast = 3)) // healing between the hits
    }

    private fun row(tier: Int, accuracy: Double = 1.0) = FoeRow("sneasler", "Sneasler", "Rock Slide", 51.0, 60.0, tier, 1.0, accuracy, null, 0.0, 0.0, 4, true, true, "")

    @Test fun theTableNeverContradictsTheCount() {
        assertEquals("2HKO", foeLine(row(2), survives = false).word)
        assertEquals("3 hits", foeLine(row(0), survives = false).word) // it heals, so two hits do not beat it
        assertTrue(foeLine(row(2, 0.9), survives = false).spoken.endsWith("hits 90% of the time"))
        assertEquals("No attack", foeLine(row(2), survives = true).attack)
    }

    /** Every cost of a plan is a line of its own, and none is lost. */
    @Test fun costsReadAsLines() {
        val t = optimizeTeam(OptimizeFixtures.data, OptimizeFixtures.ownerTeam, (0..5).associateWith { RoleChoice.AUTO }, OptimizeFixtures.top(20))
        val m = t.members.first { it.changed }
        assertEquals(
            listOf("Loses OHKO on Sneasler", "Now OHKO'd by Rillaboom", "And 2 more", "Gives up OHKO on Kingambit (Aura Sphere)"),
            optimizeCosts(m.copy(scoreNote = null, loses = "Loses: OHKO on Sneasler · now OHKO'd by Rillaboom · 2 more · Gives up: OHKO on Kingambit (Aura Sphere)")),
        )
        assertEquals(emptyList<String>(), optimizeCosts(m.copy(scoreNote = null, loses = null)))
    }

    /** A role that lowers the score starts unticked, but not the only change: without a box it could never be ticked. */
    @Test fun aLoweringRoleStartsUntickedOnlyWhereItHasABox() {
        val t = optimizeTeam(OptimizeFixtures.data, OptimizeFixtures.ownerTeam, (0..5).associateWith { RoleChoice.AUTO }, OptimizeFixtures.top(20))
        val m = t.members.first { it.changed }.copy(teamScore = 80.0 to 78.0)
        val other = m.copy(slot = (m.slot + 1) % 6, teamScore = 80.0 to 81.0)
        assertEquals(setOf(m.slot), optimizeUnticked(t.copy(members = listOf(m, other))))
        assertEquals(emptySet<Int>(), optimizeUnticked(t.copy(members = listOf(m))))
    }

    /** What the search found is for the team it worked on: another team drops it, the same team keeps it. */
    @Test fun anotherTeamDropsTheRun() {
        val team = OptimizeFixtures.ownerTeam
        val run = TeamOptimizeRun(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default))
        run.start(OptimizeFixtures.data, team, mapOf(0 to RoleChoice.AUTO), OptimizeFixtures.top(20), doubles = true)
        run.follow(team)
        assertEquals(null, run.message)
        run.follow(team.reversed())
        assertEquals(false, run.running)
        assertEquals(null, run.preview)
        assertEquals(TEAM_CHANGED, run.message)
    }
}
