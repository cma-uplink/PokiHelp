package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Not all physical but special also, so Intimidate doesn't wall them off" (owner 2026-12-31). */
class AttackMixTest {
    private val brain = MetaBrainFixture.brain
    private fun mon(id: String, ability: String, vararg moves: String) =
        TeamSlot(id, ability = ability, nature = Nature.SERIOUS, sp = Stats(32, 0, 0, 0, 0, 32), moves = moves.toList() + List(4 - moves.size) { null })

    private val garchomp = mon("garchomp", "roughskin", "earthquake", "dragonclaw", "rockslide", "protect")
    private val sneasler = mon("sneasler", "unburden", "closecombat", "direclaw", "fakeout", "protect")
    private val rillaboom = mon("rillaboom", "grassysurge", "woodhammer", "grassyglide", "fakeout", "protect")
    private val basculegion = mon("basculegion", "adaptability", "wavecrash", "lastrespects", "aquajet", "protect")
    private val kingambit = mon("kingambit", "defiant", "suckerpunch", "kowtowcleave", "ironhead", "protect")
    private val primarina = mon("primarina", "liquidvoice", "moonblast", "hypervoice", "energyball", "protect")
    private val whimsicott = mon("whimsicott", "prankster", "tailwind", "moonblast", "encore", "protect")
    private fun mix(vararg s: TeamSlot) = attackMix(brain, brain.membersOf(s.toList()))

    @Test fun allPhysicalIsWarnedAboutAndNamesIntimidate() {
        val m = mix(garchomp, sneasler, rillaboom, basculegion)!!
        println("MIX ${m.text}")
        assertEquals("All physical", m.word)
        assertTrue(m.oneSided)
        assertEquals("Intimidate weakens 4 of 4: add a special attacker", m.short.first())
        assertTrue(m.text, m.text.startsWith("All 4 of your attackers are physical. One Intimidate (") && m.text.endsWith("weakens them all: add a special attacker."))
    }

    @Test fun aSupportersSingleAttackIsNoSpecialAttacker() = assertEquals("All physical", mix(garchomp, sneasler, rillaboom, whimsicott)?.word)

    @Test fun whoIntimidateHelpsIsNotCalledWeakened() {
        val m = mix(garchomp, sneasler, kingambit)!!
        assertTrue(m.text, "Garchomp and Sneasler" in m.text && "Kingambit" !in m.text)
    }

    @Test fun aLoneSpecialAttackerIsASmallerWarningAndAMixIsNone() {
        val m = mix(garchomp, sneasler, rillaboom, basculegion, primarina)!!
        assertFalse(m.oneSided)
        assertTrue(m.text, m.text.startsWith("Only Primarina"))
        assertNull(mix(garchomp, sneasler, rillaboom, primarina))
        assertNull("two attackers say too little", mix(garchomp, sneasler))
    }

    @Test fun allSpecialAsksForAPhysicalOne() =
        assertEquals("All special", mix(primarina, mon("gardevoir", "trace", "psychic", "moonblast"), mon("heatran", "flashfire", "heatwave", "earthpower"))?.word)

    /** Teams that win events are mixed: at most one in twenty is warned about. */
    @Test fun winningTeamsAreMixed() {
        val teams = MetaBrainFixture.tournaments.tournaments.flatMap { t -> t.teams.map { it.slots } }.filter { t -> t.count { it.speciesId in data.speciesById } == 6 }
        val told = teams.mapNotNull { t -> attackMix(brain, brain.membersOf(t)) }
        println("MIX ${told.size} of ${teams.size}: ${told.groupingBy { it.word }.eachCount()}")
        assertTrue("$told", told.count { it.oneSided } * 20 <= teams.size)
    }
}
