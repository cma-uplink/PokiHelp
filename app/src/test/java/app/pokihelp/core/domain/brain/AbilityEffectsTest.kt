package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcDamage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AbilityEffectsTest {
    private fun move(id: String) = data.movesById.getValue(id)
    private fun species(id: String) = data.speciesById.getValue(id)

    @Test fun typedMoveNameSaysTheTypeAnAbilityGivesIt() {
        // Polish 0.47.1 P4: "Primarina Hyper Voice (Water, Liquid Voice): OHKO" in switch-in and weak-spot lines.
        assertEquals("Hyper Voice (Water, Liquid Voice)", typedMoveName("liquidvoice", move("hypervoice")))
        assertEquals("Hyper Voice (Fairy, Pixilate)", typedMoveName("pixilate", move("hypervoice")))
        assertEquals("Hyper Voice", typedMoveName(null, move("hypervoice")))
        assertEquals("Moonblast", typedMoveName("liquidvoice", move("moonblast")))
        assertEquals("Earthquake", typedMoveName("pixilate", move("earthquake")))
    }

    @Test fun megaLauncherBoostsPulseMovesOnly() {
        val claw = species("clawitzer")
        assertEquals(1.5, AbilityEffects.powerMultiplier("megalauncher", move("dragonpulse"), claw), 0.0)
        assertEquals(1.5, AbilityEffects.powerMultiplier("megalauncher", move("aurasphere"), claw), 0.0)
        assertEquals(1.0, AbilityEffects.powerMultiplier("megalauncher", move("surf"), claw), 0.0)
        assertEquals(1.0, AbilityEffects.powerMultiplier(null, move("dragonpulse"), claw), 0.0)
        assertEquals("Mega Launcher ×1.5", AbilityEffects.boostLabel("megalauncher", move("waterpulse")))
        assertNull(AbilityEffects.boostLabel("megalauncher", move("surf")))
    }

    @Test fun adaptabilityIsStabOnly() {
        val pz = species("porygonz")
        assertEquals(4.0 / 3, AbilityEffects.powerMultiplier("adaptability", move("hypervoice"), pz), 1e-12)
        assertEquals(1.0, AbilityEffects.powerMultiplier("adaptability", move("thunderbolt"), pz), 0.0)
        assertNull(AbilityEffects.boostLabel("adaptability", move("hypervoice")))
    }

    @Test fun ateChangesTypeAndPower() {
        assertEquals("Fairy", AbilityEffects.typeAfterAbility("pixilate", move("hypervoice")))
        assertEquals(1.2, AbilityEffects.powerMultiplier("pixilate", move("hypervoice"), species("sylveon")), 1e-12)
        assertEquals("Normal", AbilityEffects.typeAfterAbility("pixilate", move("weatherball"))) // NO_TYPE_CHANGE
        assertEquals("Water", AbilityEffects.typeAfterAbility("liquidvoice", move("hypervoice")))
        assertEquals("Psychic", AbilityEffects.typeAfterAbility(null, move("psychic")))
    }

    @Test fun statDoublersAndPowerCaps() {
        val az = species("azumarill")
        assertEquals(2.0, AbilityEffects.powerMultiplier("hugepower", move("playrough"), az), 0.0)
        assertEquals(1.0, AbilityEffects.powerMultiplier("hugepower", move("surf"), az), 0.0)
        assertEquals(1.5, AbilityEffects.powerMultiplier("technician", move("bulletseed"), az), 0.0)
        assertEquals(1.0, AbilityEffects.powerMultiplier("technician", move("seedbomb"), az), 0.0)
    }

    @Test fun partnerImmunities() {
        assertTrue(AbilityEffects.partnerImmuneTo("levitate", "Ground")); assertTrue(AbilityEffects.partnerImmuneTo("waterabsorb", "Water"))
        assertTrue(AbilityEffects.partnerImmuneTo("stormdrain", "Water")); assertTrue(AbilityEffects.partnerImmuneTo("telepathy", "Fire"))
        assertFalse(AbilityEffects.partnerImmuneTo("levitate", "Water")); assertFalse(AbilityEffects.partnerImmuneTo(null, "Ground"))
        assertNotNull(AbilityEffects.partnerEffect("armortail")); assertNull(AbilityEffects.partnerEffect("levitate"))
    }

    @Test fun everyIdAndNameIsInTheData() {
        assertEquals(emptySet<String>(), AbilityEffects.covered - data.abilitiesById.keys)
        AbilityEffects.covered.forEach { assertEquals(it, data.abilitiesById.getValue(it).name, AbilityEffects.names.getValue(it)) }
    }

    /** The table and the calc can't drift: every covered ability, on every damaging move, boosts as much as the calc says. */
    @Test fun everyBoostAgreesWithTheCalc() {
        val attacker = Battler(listOf("Normal"), Stats(200, 200, 150, 200, 150, 100))
        val defender = Battler(listOf("Normal"), Stats(200, 150, 150, 150, 150, 100))
        val user = species("porygonz")
        val field = Field(doubles = false)
        var checked = 0
        for (a in AbilityEffects.covered) for (move in data.movesById.values) {
            if (move.category == "Status" || move.power <= 0) continue
            val base = calcDamage(attacker, defender, move.copy(type = AbilityEffects.typeAfterAbility(a, move)), field, data.typeChart)
            if (base.rolls.max() < 40 || base.effects.any { it.id == move.id }) continue
            val got = calcDamage(attacker.copy(ability = a), defender, move, field, data.typeChart)
            val expected = AbilityEffects.powerMultiplier(a, move, user)
            // 4% exactly is in: Huge Power Mach Punch is 96 / 50 = 1.92 (the formula's +2 shrinks the ratio), 1e-16 over in floats.
            assertEquals("$a ${move.id}", expected, got.rolls.max() / base.rolls.max().toDouble(), 0.04 * expected + 1e-9)
            checked++
        }
        assertTrue(checked > 1000)
    }
}
