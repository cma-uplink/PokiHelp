package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The build-around support function (spec 2026-12-25 "Engine"): cover, roles and plan, each pinned by direction. */
class AnchorSupportTest {
    private fun m(id: String, vararg moves: String, ability: String? = null) = memberFacts(data, mon(id, *moves, ability = ability))!!

    private val garchomp = m("garchomp", "earthquake", "rockslide", "protect")
    private val torkoal = m("torkoal", "eruption", "heatwave", "earthquake", "protect", ability = "drought")

    @Test fun coverIsFullWhenAPartnerResistsEachAnchorWeakness() {
        // Garchomp: Ice ×4, Dragon and Fairy ×2. Metagross (Steel/Psychic) resists all three.
        val metagross = m("metagross", "flashcannon", "psychic", "protect")
        assertEquals(1.0, anchorCover(garchomp, listOf(metagross)), 1e-9)
        // Farigiraf (Normal/Psychic) resists none of them: no cover. Torkoal (Fire) resists Ice and Fairy: two of three.
        val farigiraf = m("farigiraf", "psychic", "protect")
        assertEquals(0.0, anchorCover(garchomp, listOf(farigiraf)), 1e-9)
        assertEquals(2.0 / 3, anchorCover(garchomp, listOf(torkoal)), 1e-9)
        assertTrue(anchorSupport(garchomp, listOf(metagross), SpeedPlan.NONE, data.typeChart) > anchorSupport(garchomp, listOf(farigiraf), SpeedPlan.NONE, data.typeChart))
    }

    @Test fun slowAnchorScoresHigherWithTrickRoomPlan() {
        val hatterene = m("hatterene", "trickroom", "psychic", "dazzlinggleam", "protect")
        val metagross = m("metagross", "flashcannon", "psychic", "protect")
        val rest = listOf(m("garchomp", "earthquake", "rockslide", "protect"), m("incineroar", "fakeout", "heatwave", "protect", ability = "intimidate"))
        val withSetter = rest + hatterene
        val without = rest + metagross
        val trPlan = speedPlan(withSetter + torkoal)
        assertEquals(SpeedPlan.TRICK_ROOM, trPlan)
        val noPlan = speedPlan(without + torkoal)
        assertTrue(anchorSupport(torkoal, withSetter, trPlan, data.typeChart) > anchorSupport(torkoal, without, noPlan, data.typeChart))
        assertEquals(1.0, anchorPlanFit(torkoal, withSetter, trPlan), 1e-9)
        assertEquals(0.0, anchorPlanFit(torkoal, without, noPlan), 1e-9)
        val support = anchorSupport(torkoal, withSetter, trPlan, data.typeChart)
        assertTrue("$support", support in 0.0..1.0)
    }

    @Test fun rolesTheAnchorBringsItselfAreNotNeeds() {
        val incineroar = m("incineroar", "fakeout", "heatwave", "protect", ability = "intimidate")
        val needs = anchorNeeds(incineroar)
        assertFalse(needs.toString(), AnchorNeed.FAKE_OUT in needs)
        assertFalse(needs.toString(), AnchorNeed.INTIMIDATE in needs)
        assertTrue(needs.toString(), AnchorNeed.REDIRECTION in needs && AnchorNeed.SPEED in needs)
        // A slow anchor that sets its own Trick Room does not need a setter.
        val hatterene = m("hatterene", "trickroom", "psychic", "dazzlinggleam", "protect")
        assertFalse(AnchorNeed.SPEED in anchorNeeds(hatterene))
        // A Fake Out partner adds nothing to an anchor that has Fake Out.
        val partner = m("incineroar", "fakeout", "heatwave", "protect", ability = "blaze")
        val plain = m("incineroar", "heatwave", "protect", ability = "blaze")
        assertEquals(anchorRolesMet(incineroar, listOf(plain)), anchorRolesMet(incineroar, listOf(partner)), 1e-9)
        assertTrue(anchorRolesMet(torkoal, listOf(partner)) > anchorRolesMet(torkoal, listOf(plain)))
    }

    @Test fun enablerIsANeedMetForASlowStartAnchor() {
        val gigas = m("regigigas", "crushgrip", "knockoff", "highhorsepower", "protect")
        assertEquals(AnchorNeed.ENABLER, anchorNeeds(gigas).first())
        assertFalse(AnchorNeed.ENABLER in anchorNeeds(gigas, doubles = false))
        assertFalse(AnchorNeed.ENABLER in anchorNeeds(garchomp))
        val swap = m("oranguru", "psychic", "protect", "skillswap")
        val plain = m("oranguru", "psychic", "protect")
        assertTrue(anchorRolesMet(gigas, listOf(swap)) > anchorRolesMet(gigas, listOf(plain)))
        val reasons = anchorReasons(gigas, swap, SpeedPlan.NONE)
        assertEquals("Removes Regigigas's Slow Start (Skill Swap)", reasons.first().text)
    }
}
