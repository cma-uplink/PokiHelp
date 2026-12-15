package app.pokihelp.core.domain

import app.pokihelp.core.domain.damage.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusRulesTest {
    private fun reason(s: Status, vararg types: String, ability: String? = null) = StatusRules.blockReason(s, types.toList(), ability)

    @Test fun typeImmunities() {
        assertEquals("Fire types can't be burned", reason(Status.BURN, "Fire", "Dark"))
        assertEquals("Electric types can't be paralyzed", reason(Status.PARALYSIS, "Electric"))
        assertEquals("Poison types can't be poisoned", reason(Status.POISON, "Grass", "Poison"))
        assertEquals("Poison types can't be poisoned", reason(Status.TOXIC, "Poison"))
        assertEquals("Steel types can't be poisoned", reason(Status.TOXIC, "Fire", "Steel"))
        assertEquals("Ice types can't be frozen", reason(Status.FREEZE, "ice"))
    }

    @Test fun grassCanSleepAndOtherPairsAreAllowed() {
        assertNull(reason(Status.SLEEP, "Grass"))
        assertNull(reason(Status.BURN, "Water"))
        assertNull(reason(Status.PARALYSIS, "Ground")) // Thunder Wave fails on Ground, but Nuzzle and Body Slam don't
        assertNull(reason(Status.FREEZE, "Fire"))
        assertNull(reason(Status.NONE, "Fire", ability = "comatose"))
        assertTrue(StatusRules.allowed(Status.POISON, listOf("Normal"), "intimidate"))
    }

    @Test fun abilityImmunities() {
        assertEquals("Water Veil prevents burns", reason(Status.BURN, "Water", ability = "waterveil"))
        assertEquals("Water Bubble prevents burns", reason(Status.BURN, "Water", ability = "waterbubble"))
        assertEquals("Thermal Exchange prevents burns", reason(Status.BURN, "Dragon", ability = "thermalexchange"))
        assertEquals("Limber prevents paralysis", reason(Status.PARALYSIS, "Normal", ability = "limber"))
        assertEquals("Immunity prevents poisoning", reason(Status.TOXIC, "Normal", ability = "immunity"))
        assertEquals("Pastel Veil prevents poisoning", reason(Status.POISON, "Psychic", ability = "pastelveil"))
        assertEquals("Insomnia prevents sleep", reason(Status.SLEEP, "Dark", ability = "insomnia"))
        assertEquals("Vital Spirit prevents sleep", reason(Status.SLEEP, "Fighting", ability = "vitalspirit"))
        assertEquals("Sweet Veil prevents sleep", reason(Status.SLEEP, "Fairy", ability = "sweetveil"))
        assertEquals("Magma Armor prevents freezing", reason(Status.FREEZE, "Rock", ability = "magmaarmor"))
        assertNull(reason(Status.BURN, "Normal", ability = "limber"))
    }

    @Test fun comatoseAndPurifyingSaltBlockEverything() {
        for (s in Status.entries - Status.NONE) {
            assertEquals("Comatose prevents every status", reason(s, "Normal", ability = "comatose"))
            assertEquals("Purifying Salt prevents every status", reason(s, "Rock", ability = "purifyingsalt"))
        }
    }

    @Test fun typeReasonWinsOverAbility() {
        assertEquals("Fire types can't be burned", reason(Status.BURN, "Fire", ability = "waterveil"))
    }
}
