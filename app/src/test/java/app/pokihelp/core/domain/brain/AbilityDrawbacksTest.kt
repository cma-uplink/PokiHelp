package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ability-aware picks (spec 2026-12-25 §12): Slow Start, Truant and Defeatist, the partners that lift them, the usage bonus. */
class AbilityDrawbacksTest {
    private val brain = BrainFixtures.brain()
    private val gigas = mon("regigigas", "crushgrip", "knockoff", "highhorsepower", "protect")
    private fun oranguru(vararg extra: String) = mon("oranguru", "psychic", "protect", "trickroom", *extra)
    private val rest = listOf(
        mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate"),
        mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect"),
        mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect"),
        mon("pelipper", "hurricane", "weatherball", "tailwind", "protect", ability = "drizzle"),
    )

    @Test fun drawbackTable() {
        assertEquals(Drawback.SLOW_START, drawbackOf("slowstart"))
        assertEquals(Drawback.TRUANT, drawbackOf("truant"))
        assertEquals(Drawback.DEFEATIST, drawbackOf("defeatist"))
        assertNull(drawbackOf("intimidate"))
        assertNull(drawbackOf(null))
        assertEquals("Slow Start: half Attack and Speed for 5 turns", Drawback.SLOW_START.reason)
        assertEquals("Truant: moves only every other turn", Drawback.TRUANT.reason)
        assertEquals(Drawback.SLOW_START, brain.member(gigas)!!.drawback)
        assertEquals(null, brain.member(oranguru())!!.enabler)
        assertEquals("skillswap", brain.member(oranguru("skillswap"))!!.enabler?.id)
        // Role Play copies an ability, it does not remove one.
        assertFalse("roleplay" in ENABLER_MOVES)
    }

    @Test fun slowStartHalvesItsDuelsUntilLifted() {
        val m = brain.member(gigas)!!
        assertTrue(m.cells.sum() < m.cellsIn(trickRoom = false, lifted = true).sum())
        assertTrue(m.cells.sum() <= m.cellsIn(trickRoom = false, lifted = false).sum() + 1e-9)
        // A member with no drawback reads the same cells either way.
        val chomp = brain.member(rest[1])!!
        assertTrue(chomp.cells.contentEquals(chomp.cellsIn(trickRoom = false, lifted = true)))
    }

    @Test fun regigigasWithoutAnEnablerScoresBelowTheSameTeamWithSkillSwap() {
        val without = brain.score(listOf(gigas, oranguru()) + rest)
        val with = brain.score(listOf(gigas, oranguru("skillswap")) + rest)
        assertTrue("${without.total} vs ${with.total}", with.total > without.total)
        val texts = { s: TeamScore -> s.parts.flatMap { it.reasons }.map { it.text } }
        assertTrue(texts(without).toString(), "Slow Start: half Attack and Speed for 5 turns" in texts(without))
        assertFalse("Slow Start: half Attack and Speed for 5 turns" in texts(with))
        val ms = brain.membersOf(listOf(gigas, oranguru("skillswap")) + rest)
        assertEquals(listOf("Removes Regigigas's Slow Start (Skill Swap)"), enablerReasons(ms[1], ms, doubles = true).map { it.text })
        assertTrue(enablerReasons(ms[2], ms, doubles = true).isEmpty())
        // Singles: a partner can't swap abilities with it, so nothing lifts the drawback.
        assertTrue(enablerReasons(ms[1], ms, doubles = false).isEmpty())
    }

    @Test fun defeatistPenaltyIsSmall() {
        fun total(ability: String) = brain.score(listOf(mon("regigigas", "crushgrip", "knockoff", "highhorsepower", "protect", ability = ability)) + rest).total
        val plain = total("clearbody")
        val defeatist = plain - total("defeatist")
        val slowStart = plain - total("slowstart")
        // About one duel cell (2026-12-27: with accuracy in duels plain Regigigas wins a little more, so the gap is 1.4 of 100).
        assertTrue("defeatist $defeatist", defeatist > 0.0 && defeatist < 1.5)
        // Weather in duels (coach 2026-12-27) moved one cell: Slow Start still costs well over twice what Defeatist does.
        assertTrue("slow start $slowStart vs defeatist $defeatist", slowStart > defeatist * 2.5)
    }

    @Test fun soloValueCountsTheDrawback() {
        val plain = brain.member(mon("regigigas", "crushgrip", "knockoff", "highhorsepower", "protect", ability = "clearbody"))!!
        assertTrue(brain.soloValue(brain.member(gigas)!!) < brain.soloValue(plain) - 0.25)
    }

    @Test fun usageBonusCapsAndTapers() {
        assertEquals(0.3, usageBonus(1), 1e-9)
        assertEquals(0.0, usageBonus(50), 1e-9)
        assertEquals(0.0, usageBonus(51), 1e-9)
        assertEquals(0.0, usageBonus(200), 1e-9)
        assertEquals(0.0, usageBonus(null), 1e-9)
        assertEquals(0.0, usageBonus(0), 1e-9)
        assertTrue(usageBonus(10) in usageBonus(25)..0.3 && usageBonus(25) > 0.0)
        assertTrue((1..60).all { usageBonus(it) <= 0.3 + 1e-9 })
    }

    @Test fun usageBonusReadsTheBrainsUsageOrder() {
        val threats = app.pokihelp.core.data.meta.BrainThreats(BrainFixtures.sun, "Test", "Test", isSample = false, usageOrder = listOf("garchomp", "incineroar"))
        val b = DefaultTeamBrain(BrainContext(data, true, emptyList(), BrainFixtures.meta, threats))
        assertEquals(1, b.usageRank("garchomp"))
        assertEquals(2, b.usageRank("incineroar"))
        assertNull(b.usageRank("regigigas"))
        val chomp = b.member(rest[1])!!
        val plain = DefaultTeamBrain(BrainContext(data, true, emptyList(), BrainFixtures.meta, threats.copy(usageOrder = emptyList())))
        assertEquals(0.3, b.soloValue(chomp) - plain.soloValue(plain.member(rest[1])!!), 1e-9)
    }

    @Test fun bestSixWithoutAnAnchorPrefersAComparablePokemonOverSlowStart() {
        val owned = listOf("regigigas", "incineroar", "garchomp", "kingambit", "talonflame", "pelipper", "archaludon").map { OwnedEntry(it) }
        val best = BrainFixtures.fresh(owned = owned).bestSix(BestSixOptions(ownedOnly = true))
        assertFalse(best.slots.toString(), best.slots.any { it.speciesId == "regigigas" })
    }
}
