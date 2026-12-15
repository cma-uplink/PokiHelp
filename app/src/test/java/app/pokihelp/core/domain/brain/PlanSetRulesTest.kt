package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each rule behind a plan set or a member, pinned by the case that showed it was missing. */
class PlanSetRulesTest {
    private val b = brain()
    private fun build(id: String, plan: TeamPlan, ability: String? = null, item: String? = null, forced: List<String> = emptyList(), others: List<Member> = emptyList()): List<String?> =
        b.builds.propose(TeamSlot(id, ability = ability, item = item), others, b.builds.needs(others, plan), forced).slot.moves

    @Test fun priorityOnItsOwnTerrainCounts() { val p = b.builds.propose(TeamSlot("rillaboom", ability = "grassysurge"), emptyList(), b.builds.needs(emptyList(), TeamPlan.OVERALL)); assertTrue(p.picks.joinToString { it.move.id + it.move.priority + ":" + it.value.toInt() } + " " + p.slot.ability, "grassyglide" in p.slot.moves) }

    @Test fun itsOwnPsychicTerrainStopsFakeOutAndRedirectionGuardsTheSetter() {
        val m = build("indeedeef", TeamPlan.TRICK_ROOM, "psychicsurge", forced = listOf("trickroom"))
        assertTrue(m.toString(), "followme" in m && "fakeout" !in m)
    }

    @Test fun intimidateWantsToPivotAndCloseCombatsDropsCost() {
        val m = build("incineroar", TeamPlan.OVERALL, "intimidate")
        assertTrue(m.toString(), "partingshot" in m && "closecombat" !in m && "fakeout" in m)
        assertFalse("A bulky Fake Out user spends no slot on Protect", "protect" in m)
    }

    @Test fun pranksterPutsItsSpeedControlAndEncoreFirst() {
        val m = build("whimsicott", TeamPlan.TAILWIND, "prankster", forced = listOf("tailwind"))
        assertTrue(m.toString(), "tailwind" in m && "encore" in m)
    }

    @Test fun aSetterByAbilitySpendsItsFreeTurnOnTailwind() = assertTrue("tailwind" in build("pelipper", TeamPlan.RAIN, "drizzle"))

    @Test fun movesThatHalveItsNextAttackLoseOutOnASetter() = assertTrue("leafstorm" !in build("abomasnow", TeamPlan.SNOW, item = "abomasite"))

    @Test fun hugePowerMakesItAPhysicalAttacker() {
        val m = build("azumarill", TeamPlan.RAIN, "hugepower").mapNotNull { it?.let(data.movesById::get) }.filter { it.category != "Status" }
        assertTrue(m.toString(), m.all { it.category == "Physical" })
    }

    @Test fun aMegaWithNoPartInThePlanDoesNotTakeTheMegaSlot() {
        val judge = b.judge(TeamPlan.RAIN)
        val bare = b.member(mon("steelix", "ironhead", "highhorsepower", "protect", "bodypress", ability = "sturdy"))!!
        val mega = b.member(bare.slot.copy(item = "steelixite"))!!
        assertFalse(judge.allows(bare, mega, emptyList()))
        val zard = b.member(mon("charizard", "heatwave", "weatherball", "protect", "solarbeam"))!!
        assertTrue(b.judge(TeamPlan.SUN).allows(zard, b.member(zard.slot.copy(item = "charizarditey"))!!, emptyList()))
    }

    @Test fun weatherThatWeakensATeammateCounts() {
        val rain = b.member(mon("pelipper", "hurricane", ability = "drizzle"))!!
        val fire = b.member(mon("camerupt", "eruption", "earthpower"))!!
        assertTrue(b.judge(TeamPlan.TRICK_ROOM).soured(listOf(rain, fire)) == 1)
    }

    @Test fun aMemberWithNoJobIsIdle() {
        val judge = b.judge(TeamPlan.SUN)
        assertTrue(judge.idle(judge.facts(b.member(mon("registeel", "ironhead", "bodypress", "protect", "earthquake"))!!)))
        assertFalse(judge.idle(judge.facts(b.member(mon("incineroar", "fakeout", "flareblitz", "partingshot", ability = "intimidate"))!!)))
    }
}
