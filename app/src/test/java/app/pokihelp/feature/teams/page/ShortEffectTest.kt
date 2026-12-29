package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one short line an item or ability has in a list ([shortEffect]). */
class ShortEffectTest {
    @Test fun aMegaStoneSaysWhatItMakes() {
        assertEquals("Turns it into Mega Garchomp", shortEffect("If held by a Garchomp, this item allows it to Mega Evolve into Mega Garchomp."))
        assertEquals("Turns it into Mega Absol Z", shortEffect("If held by an Absol, this item allows it to Mega Evolve into Mega Absol Z in battle."))
        assertEquals("Turns it into Mega Slowbro", shortEffect("If held by a Slowbro (not Galarian Slowbro), this item allows it to Mega Evolve."))
        assertEquals("Turns it into Mega Aggron", shortEffect("If held by an Aggron, this item allows it to Mega Evolve in battle."))
    }

    @Test fun theUsualItemsReadShort() {
        assertEquals("Speed is 1.5×, one move only", shortEffect("Holder's Speed is 1.5×, but it can only select the first move it executes."))
        assertEquals("Halves one super effective Ice hit", shortEffect("Halves damage taken from a supereffective Ice-type attack. Single use."))
        assertEquals("Rain Dance lasts 8 turns, not 5", shortEffect("Holder's use of Rain Dance lasts 8 turns instead of 5."))
        assertEquals("Restores 1/4 max HP when at 1/2 max HP or less, once", shortEffect("Restores 1/4 max HP when at 1/2 max HP or less. Single use."))
    }

    @Test fun anAbilitySpeaksOfThePokemonAsIt() {
        assertEquals("Its Attack is doubled", shortEffect("This Pokémon's Attack is doubled."))
        assertEquals("Pokémon making contact with it lose 1/8 of their max HP", shortEffect("Pokémon making contact with this Pokémon lose 1/8 of their max HP."))
    }

    @Test fun noEffectOfTheGameIsLostOrLonger() {
        val data = RealData.data
        (data.itemsById.values.map { it.desc } + data.abilitiesById.values.map { it.desc }).filter { it.isNotBlank() }.forEach { d ->
            val short = shortEffect(d)
            assertTrue(d, short.isNotBlank() && short.length <= d.length)
        }
    }
}
