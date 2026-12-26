package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.damage.priorityLands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Builds and picks respect priority blockers (owner 2026-12-26): own Psychic Terrain, a common foe's Armor Tail, Gale Wings and Triage. */
class PriorityBlockBrainTest {
    private fun move(id: String) = data.movesById.getValue(id)
    private fun species(id: String) = data.speciesById.getValue(id)
    private fun member(s: TeamSlot) = memberFacts(data, s)!!
    private val adv = BuildAdvisor(data, doubles = true, threats = emptyList())
    private val indeedee = mon("indeedeef", "followme", "psychic", ability = "psychicsurge")

    @Test fun priorityScoresNothingUnderYourOwnPsychicTerrainAndSaysWhy() {
        val ambit = species("kingambit")
        val plain = adv.damageUtility(move("suckerpunch"), emptyList(), ambit, "defiant", adv.needs(emptyList()), slower = true)
        val psychic = adv.damageUtility(move("suckerpunch"), emptyList(), ambit, "defiant", adv.needs(listOf(member(indeedee))), slower = true)
        assertEquals(plain.value - 8.0, psychic.value, 1e-9)
        assertTrue(plain.reasons.any { it.text == "Priority: hits before faster foes" })
        assertTrue(psychic.reasons.any { it.text == "Your Psychic Terrain stops it on grounded foes" && it.tone == Tone.WARN })
    }

    @Test fun fakeOutIsWorthLessBesidePsychicSurgeAndACommonArmorTailIsNamed() {
        val roar = species("incineroar")
        val fake = move("fakeout")
        assertEquals(70.0, adv.utility(fake, emptyList(), roar, "intimidate", adv.needs(emptyList()), false, false).value, 1e-9)
        val blocked = adv.utility(fake, emptyList(), roar, "intimidate", adv.needs(listOf(member(indeedee))), false, false)
        assertEquals(30.0, blocked.value, 1e-9)
        assertEquals("Your Psychic Terrain stops Fake Out on grounded foes", blocked.reasons.first().text)
        val giraf = member(mon("farigiraf", "trickroom", "psychic", ability = "armortail"))
        val vsGiraf = BuildAdvisor(data, doubles = true, threats = listOf(giraf), threatTag = "Top 20")
        val warned = vsGiraf.utility(fake, emptyList(), roar, "intimidate", vsGiraf.needs(emptyList()), false, false)
        assertEquals(70.0, warned.value, 1e-9) // said, not scored: one foe out of many
        assertTrue(warned.reasons.any { it.text == "Farigiraf's Armor Tail blocks it (Top 20)" && it.tone == Tone.WARN })
        // A Mold Breaker user ignores it.
        assertFalse(vsGiraf.utility(fake, emptyList(), roar, "moldbreaker", vsGiraf.needs(emptyList()), false, false).reasons.any { "Armor Tail" in it.text })
    }

    @Test fun galeWingsAndTriageCountAsPriority() {
        val talon = member(TeamSlot("talonflame", "galewings", null, Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("bravebird", "flareblitz", null, null)))
        assertTrue(Role.PRIORITY in talon.roles)
        assertFalse(Role.PRIORITY in member(TeamSlot("talonflame", "flamebody", null, Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("bravebird", "flareblitz", null, null))).roles)
        val d = bestDuelHit(data, talon, member(mon("garchomp", "earthquake", "dragonclaw")), doubles = true)!!
        assertEquals(if (d.moveId == "bravebird") 1 else 0, d.priority)
    }

    @Test fun aGapFixCountsPriorityOnlyWhenTheThreatDoesntBlockIt() {
        assertTrue(priorityLands(move("suckerpunch"), "defiant", "roughskin"))
        assertFalse(priorityLands(move("suckerpunch"), "defiant", "armortail"))
        assertTrue(priorityLands(move("suckerpunch"), "moldbreaker", "armortail"))
        assertTrue(priorityLands(move("bravebird"), "galewings", "roughskin"))
        assertFalse(priorityLands(move("earthquake"), null, null))
    }

    @Test fun armorTailTellsItsPartnerJob() {
        assertEquals("Blocks Fake Out and other priority moves aimed at your side", AbilityEffects.partnerEffect("armortail"))
    }
}
