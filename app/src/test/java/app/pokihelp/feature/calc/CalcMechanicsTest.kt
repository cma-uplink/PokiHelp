package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The calc screen's view of the mechanics: abilities, the Applied line, warnings, accuracy and weather setters. */
class CalcMechanicsTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)
    private val d = defaultInputs(data)

    @Test fun defaultAbilityPrefersIntimidateThenAModelledOne() {
        assertEquals("intimidate", defaultAbility(species("incineroar")))
        assertEquals("sandveil", defaultAbility(species("garchomp"))) // the first the calc models (Sand Veil: accuracy in sand)
        assertEquals("blaze", defaultAbility(species("charizard"))) // both modelled: slot order wins
        assertEquals(listOf("sandveil", "roughskin"), speciesAbilities(species("garchomp")))
    }

    @Test fun appliedLineNamesWhatChangedTheNumber() {
        // Default: Garchomp (Life Orb) Earthquake into Intimidate Incineroar, Doubles.
        val s = buildState(d, data)
        assertEquals("Applied: Intimidate Atk −1, Life Orb ×1.3", s.applied)
        // Off, or a special move it does not touch: not listed.
        assertEquals("Applied: Life Orb ×1.3", buildState(d.copy(defender = d.defender.copy(intimidate = false)), data).applied)
        assertEquals("Applied: Life Orb ×1.3", buildState(d.copy(attacker = d.attacker.copy(moveId = "flamethrower")), data).applied)
        val sun = buildState(d.copy(attacker = withSpecies(d.attacker, species("charizard"), data).copy(moveId = "flamethrower"), field = d.field.copy(weather = Weather.SUN)), data)
        assertTrue(sun.applied!!, "Sun: Fire ×1.5" in sun.applied!!)
    }

    // Showdown: the attacker's ability decides what the defender's Intimidate does; the Applied line names it only when it changed the rolls.
    private fun facing(ability: String, move: String = "earthquake") = buildState(d.copy(attacker = d.attacker.copy(ability = ability, moveId = move)), data)
    /** The same attacker with Intimidate off and [boost] on the stepper (the move's attacking stat). */
    private fun asIf(ability: String, boost: Int, move: String = "earthquake") =
        buildState(d.copy(attacker = d.attacker.copy(ability = ability, moveId = move, boost = boost), defender = d.defender.copy(intimidate = false)), data)

    @Test fun abilitiesThatBlockIntimidateTakeNoDrop() {
        for (a in listOf("clearbody", "whitesmoke", "fullmetalbody", "hypercutter", "innerfocus", "oblivious", "owntempo", "scrappy", "mirrorarmor")) {
            val s = facing(a)
            assertEquals(a, asIf(a, 0).result.rolls, s.result.rolls)
            assertEquals(a, "Applied: Life Orb ×1.3", s.applied)
        }
    }

    @Test fun abilitiesThatTurnIntimidateAround() {
        for (a in listOf("defiant", "contrary", "guarddog")) {
            val s = facing(a)
            assertEquals(a, asIf(a, 1).result.rolls, s.result.rolls)
            assertEquals(a, "Applied: ${abilityById(data, a).name} Atk +1 (Intimidate), Life Orb ×1.3", s.applied)
        }
        val simple = facing("simple")
        assertEquals(asIf("simple", -2).result.rolls, simple.result.rolls)
        assertEquals("Applied: Intimidate Atk −2 (Simple), Life Orb ×1.3", simple.applied)
        // Competitive: Atk -1 still hurts a physical move; a special move gets SpA +2.
        assertEquals(asIf("competitive", -1).result.rolls, facing("competitive").result.rolls)
        assertEquals("Applied: Intimidate Atk −1, Life Orb ×1.3", facing("competitive").applied)
        val special = facing("competitive", "flamethrower")
        assertEquals(asIf("competitive", 2, "flamethrower").result.rolls, special.result.rolls)
        assertEquals("Applied: Competitive SpA +2 (Intimidate), Life Orb ×1.3", special.applied)
    }

    @Test fun anAbilityChampionsLacksIsMarkedButCounted() {
        val tinted = d.copy(attacker = d.attacker.copy(ability = "tintedlens"))
        val s = buildState(tinted, data)
        assertEquals("Tinted Lens: not in Champions yet", s.warning)
        assertNull(buildState(d, data).warning)
        assertTrue("tintedlens" in data.notInChampionsAbilities)
        assertTrue(s.allAbilities.any { it.id == "tintedlens" && !it.champions })
    }

    @Test fun levitateBlocksEarthquakeWithAPlainSentence() {
        val gengar = d.copy(defender = withSpecies(d.defender, species("rotom"), data).copy(ability = "levitate"))
        val s = buildState(gengar, data)
        assertEquals(0.0, s.result.effectiveness, 0.0)
        assertEquals("Levitate makes Rotom immune to Earthquake.", s.sentence)
    }

    @Test fun lowHpAndStatusReachTheEngine() {
        val blaze = d.copy(
            attacker = withSpecies(d.attacker, species("charizard"), data).copy(moveId = "flamethrower", ability = "blaze", hpPercent = 33),
            defender = d.defender.copy(status = Status.BURN),
        )
        val low = buildState(blaze, data)
        val full = buildState(blaze.copy(attacker = blaze.attacker.copy(hpPercent = 34)), data)
        assertTrue(low.result.max > full.result.max) // Blaze at a third of HP or less
        assertTrue(low.applied!!.contains("Blaze ×1.5"))
    }

    @Test fun accuracyLineCombinesMissesWithTheKo() {
        val stone = d.copy(attacker = d.attacker.copy(moveId = "stoneedge")) // 80% accurate
        val s = buildState(stone, data)
        val line = s.accuracyLine!!
        assertTrue(line, line.startsWith("With 80% accuracy: "))
        assertNull(buildState(d, data).accuracyLine) // Earthquake can't miss
    }

    @Test fun weatherSetterSetsTheFieldAndSaysSo() {
        val zard = d.copy(attacker = withSpecies(d.attacker, species("charizardmegay"), data))
        val set = withSetter(zard, data, CalcSide.ATTACKER)
        assertEquals(Weather.SUN, set.field.weather)
        assertEquals("Drought sets Sun", setterNote(data, set))
        // The user can still change the weather; the note then says what the ability would do.
        assertEquals("Drought would set Sun", setterNote(data, set.copy(field = set.field.copy(weather = Weather.RAIN))))
        assertNull(setterNote(data, d))
    }

    @Test fun weatherSpeedAbilitiesChangeTheTurnOrder() {
        // Venusaur with Chlorophyll in sun outspeeds Garchomp.
        val saur = d.copy(defender = withSpecies(d.defender, species("venusaur"), data).copy(ability = "chlorophyll"))
        val plain = buildState(saur, data).speedLine
        val sun = buildState(saur.copy(field = saur.field.copy(weather = Weather.SUN)), data).speedLine
        assertTrue(plain, plain.startsWith("Garchomp first"))
        assertTrue(sun, sun.startsWith("Venusaur first"))
    }
}
