package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OffensePartTest {
    private fun part(vararg slots: TeamSlot) = offensePart(pageInput(slots.toList()))
    private fun OffensePart.tile(type: String) = types.single { it.type == type }
    private fun mon(id: String, vararg moves: String, ability: String? = null, item: String? = null) =
        TeamSlot(id, ability, item, moves = moves.toList() + List(4 - moves.size) { null })
    private fun best(slot: TeamSlot, type: String) = part(slot).tile(type).hits.single()

    /** How many of the six hit each type super effectively, by hand. */
    @Test fun countsOfTheHandWorkedTeam() {
        val by = offensePart(pageInput()).types.associate { it.type to it.hard }
        assertEquals(
            mapOf(
                "Normal" to 0, "Fire" to 2, "Water" to 2, "Electric" to 1, "Grass" to 1, "Ice" to 3, "Fighting" to 1, "Poison" to 1, "Ground" to 2,
                "Flying" to 2, "Psychic" to 2, "Bug" to 2, "Rock" to 4, "Ghost" to 2, "Dragon" to 2, "Dark" to 1, "Steel" to 2, "Fairy" to 1,
            ), by,
        )
    }

    @Test fun gapsComeFirstAndTheOpenedTileShowsEachBestMove() {
        val part = offensePart(pageInput())
        assertEquals(listOf("Normal"), part.gaps.map { it.type })
        assertEquals("Normal", part.types.first().type)
        val steel = part.tile("Steel").hits
        assertEquals(setOf("Earthquake", "Flare Blitz"), steel.take(2).map { it.move!!.name }.toSet())
        assertEquals(listOf(2.0, 2.0), steel.take(2).map { it.multiplier })
        assertEquals("Moonblast" to 0.5, steel.single { it.form.id == "whimsicott" }.let { it.move!!.name to it.multiplier })
    }

    @Test fun noMovesIsAGuessFromItsTypesAndSupportMovesAreNot() {
        val guess = part(TeamSlot("garchomp"), mon("whimsicott", "tailwind"))
        assertEquals(listOf("Garchomp"), guess.guessed)
        val dragon = guess.tile("Dragon")
        assertEquals(1 to 1, dragon.hard to dragon.guesses)
        assertTrue(dragon.hits[0].guess)
        assertNull(dragon.hits[1].multiplier) // Tailwind hits nobody, and it was chosen: no guess
        assertFalse(part(mon("whimsicott", "tailwind")).attacks)
        assertTrue(guess.attacks)
    }

    @Test fun theCalcsOwnTypeRulesApply() {
        assertEquals(2.0, best(mon("ninetalesalola", "freezedry", ability = "snowwarning"), "Water").multiplier!!, 0.0)
        val sylveon = best(mon("sylveon", "hypervoice", ability = "pixilate"), "Dragon")
        assertEquals(2.0 to "Fairy with Pixilate", sylveon.multiplier to sylveon.note)
        assertEquals(1.0, best(mon("sylveon", "hypervoice"), "Dragon").multiplier!!, 0.0) // Pixilate isn't chosen
        val press = part(mon("hawlucha", "flyingpress", ability = "unburden")) // Fighting and Flying at once
        assertEquals(listOf(2.0, 1.0, 1.0), listOf("Grass", "Rock", "Steel").map { press.tile(it).hits.single().multiplier })
    }

    @Test fun itsOwnSunSkipsTheCharge() {
        assertNull(best(mon("torkoal", "solarbeam", ability = "drought"), "Water").note)
        assertEquals("charges first", best(mon("torkoal", "solarbeam", ability = "whitesmoke"), "Water").note)
        assertEquals("Fire in its own weather", best(mon("torkoal", "weatherball", ability = "drought"), "Grass").note)
        // Between two equal matchups, the move that lands now.
        assertEquals("Grass Knot", best(mon("venusaur", "solarbeam", "grassknot", ability = "overgrow"), "Water").move!!.name)
    }

    @Test fun fixedDamageMovesAreNoCoverage() = assertFalse(part(mon("gengar", "nightshade")).attacks)
}
