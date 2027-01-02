package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.builder.techsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A saved team keeps the plan it was built for (0.81.0). */
class TeamPlanTest {
    private val b = MetaBrainFixture.brain
    private val fill = listOf("dragonite", "rillaboom", "heatran", "sneasler", "incineroar", "garchomp")

    /** The tech's Pokémon and the usual sets of others, six in all. */
    private fun teamOf(id: String): List<TeamSlot> {
        val t = techsOf(b).first { it.id == id }
        val held = t.slots.mapNotNullTo(HashSet()) { it.item }
        val mates = MetaBrainFixture.usualTeam(*fill.filter { f -> t.slots.none { it.speciesId == f } }.toTypedArray()).map { if (it.item in held) it.copy(item = null) else it }
        return (t.slots + mates).take(TEAM_SIZE)
    }

    @Test fun aRaiseIsThePlanOfItsTeam() {
        for (id in listOf("speedswap", "skillswap", "simplebeam", "ragefist", "decorate", "contrary")) {
            val t = techsOf(b).first { it.id == id }
            val slots = teamOf(id)
            val p = teamPlan(b, slots)
            assertNotNull(id, p!!)
            // Decorate goes to whoever beats the most with it.
            if (id != "decorate") assertEquals(id, t.slots[t.star].speciesId, p.up!!.taker.id)
            assertEquals(id, 2, p.starters.size)
            assertTrue("$id ${p.turns}", p.turns.size >= 2 && p.turns.none { '—' in it })
        }
    }

    /** One without a raise (Last Resort, sleep in the sun) is known by its tech. */
    @Test fun aTechWithoutARaiseIsKnownToo() {
        for (id in listOf("lastresort", "sunsleep", "bellydrum", "gravity")) {
            val p = teamPlan(b, teamOf(id), techs = true)
            assertEquals(id, techsOf(b).first { it.id == id }.turns, p?.turns)
            assertEquals(id, 2, p!!.starters.size)
        }
    }

    @Test fun theGamePlanStartsWithIt() {
        val slots = teamOf("speedswap")
        val plan = gamePlan(b, slots)!!
        val p = teamPlan(b, slots)!!
        assertEquals(p.turns, plan.partner?.turns)
        assertEquals(setOf(0, 1), plan.leads[0].slots.toSet())
        assertTrue(plan.winCondition, plan.winCondition.startsWith("Speed Swap: "))
        // The Battle plan leads the same pair, or says who stops it.
        var led = 0
        for (foe in b.context.metaTeams.take(12)) {
            val bring = b.bringFour(slots, foe.slots)
            if (bring.lead.toSet() == setOf(0, 1)) { led++; assertTrue(bring.reasons.any { p.turns[0] in it.text }) }
            else assertTrue("${foe.name} ${bring.reasons.map { it.text }}", bring.reasons.any { it.key == "lead:plan" && "stays home here" in it.text })
        }
        assertTrue("$led", led > 0)
    }

    @Test fun ordinaryTeamsHaveNone() {
        val plain = teamPlan(b, MetaBrainFixture.usualTeam("dragonite", "rillaboom", "heatran", "sneasler", "incineroar", "kingambit"), techs = true)
        assertNull("${plain?.turns}", plain)
        val n = b.context.metaTeams.count { t -> teamPlan(b, t.slots, techs = true) != null }
        assertTrue("$n", n <= 3)
    }
}
