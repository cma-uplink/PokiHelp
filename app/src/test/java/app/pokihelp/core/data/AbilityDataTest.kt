package app.pokihelp.core.data

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AbilityDataTest {
    private val d = RealData.data

    @Test fun everySpeciesHasAnAbility() {
        assertEquals(emptyList<String>(), d.species.filter { it.abilities.slot0.isBlank() }.map { it.id })
    }

    @Test fun everyAbilityIdExists() {
        val missing = d.species.flatMap { s ->
            listOfNotNull(s.abilities.slot0, s.abilities.slot1, s.abilities.hidden).filter { it !in d.abilitiesById }.map { "${s.id}:$it" }
        }
        assertTrue("ability ids missing from abilities: $missing", missing.isEmpty())
    }
}
