package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.teams.slotUsageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SlotRoleTest {
    private val smogon = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText())
    private fun moves(vararg ids: String) = ids.map { data.movesById.getValue(it) }
    private fun sp(id: String) = data.speciesById.getValue(id)

    @Test fun farigirafWithTrickRoomIsASetterAndSpecial() {
        val r = roleOf(moves("trickroom", "psychic", "foulplay", "protect"), sp("farigiraf"), null, true)
        assertTrue(SlotRole.TRICK_ROOM_SETTER in r); assertTrue(SlotRole.SPECIAL in r); assertFalse(SlotRole.PHYSICAL in r)
    }
    @Test fun usageFillsAnEmptySet() {
        val u = slotUsageOf("farigiraf", null, smogon, true, data) // real usage.json: Trick Room 97.5%, Helping Hand 62%, Psychic 61%, Protect 54%
        assertEquals(setOf(SlotRole.TRICK_ROOM_SETTER, SlotRole.SUPPORT, SlotRole.SPECIAL), roleOf(emptyList(), sp("farigiraf"), u, true))
    }
    @Test fun clawitzerPulseSetIsSpecial() = assertEquals(setOf(SlotRole.SPECIAL), roleOf(moves("waterpulse", "darkpulse", "dragonpulse", "aurasphere"), sp("clawitzer"), null, true))
    @Test fun incineroarIsFakeOutAndPhysical() = assertEquals(setOf(SlotRole.FAKE_OUT, SlotRole.PHYSICAL), roleOf(moves("fakeout", "flareblitz", "knockoff", "partingshot"), sp("incineroar"), null, true))
    @Test fun redirectorWithOneAttackIsSupport() { val r = roleOf(moves("ragepowder", "spore", "pollenpuff", "protect"), sp("vileplume"), null, true); assertTrue(SlotRole.REDIRECT in r && SlotRole.SUPPORT in r) }
    @Test fun setupAttacker() { val r = roleOf(moves("swordsdance", "earthquake", "rockslide", "protect"), sp("garchomp"), null, true); assertTrue(SlotRole.SETUP in r && SlotRole.PHYSICAL in r && SlotRole.SUPPORT !in r) }
    @Test fun emptyAndNoUsageReadsTheBaseStats() = assertEquals(setOf(SlotRole.PHYSICAL), roleOf(emptyList(), sp("garchomp"), null, true))
    @Test fun foulPlayAloneMakesNoAttacker() = assertTrue(roleOf(moves("trickroom", "foulplay", "protect", "imprison"), sp("farigiraf"), null, true).none { it in setOf(SlotRole.PHYSICAL, SlotRole.SPECIAL, SlotRole.MIXED) })
}
