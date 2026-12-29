package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.isChecklistReason
import app.pokihelp.core.domain.builder.ChoiceFixtures.brain
import app.pokihelp.core.domain.builder.ChoiceFixtures.meganium
import app.pokihelp.core.domain.builder.ChoiceFixtures.pinsir
import app.pokihelp.core.domain.builder.ChoiceFixtures.print
import app.pokihelp.core.domain.builder.ChoiceFixtures.request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Choose my own": an honest verdict on any Pokémon, never a refusal (one builder, Task 2). */
class OwnChoiceTest {
    private fun own(r: BuilderRequest, id: String, place: Int? = null, b: DefaultTeamBrain = brain) = builderOwnChoice(b, r, id, place).also { v ->
        print(v)
        (v.good + v.catches).forEach { assertFalse(it.text, isChecklistReason(it.text)); assertFalse(it.text, "HKO" in it.text) }
    }

    @Test fun charizardBesideMegaPinsirIsRiskyWithBothSides() {
        val v = own(request(pinsir), "charizard")
        assertEquals(OwnFit.RISKY, v.fit)
        assertTrue("one Rock Slide hits both", v.catches.any { "Rock Slide" in it.text && "both" in it.text })
        assertTrue("Electric", v.catches.any { "Electric" in it.text })
        assertTrue("Fire or Steel", v.good.any { "Fire" in it.text || "Steel" in it.text || "Heat Wave" in it.text || "Flare Blitz" in it.text })
        assertEquals("charizard", v.slots!![v.place!!].speciesId)
        assertNotNull(v.gain)
        assertNull(v.impossible)
    }

    @Test fun swampertThereIsAGreatFit() {
        assertEquals(OwnFit.GREAT, own(request(pinsir), "swampert").fit)
        assertEquals(OwnFit.GREAT, own(request(pinsir, problem = BuilderProblem.Type("Rock")), "swampert").fit)
    }

    @Test fun aBlockedPokemonStillGetsAVerdict() {
        val b = DefaultTeamBrain(brain.context.copy(blocks = setOf(Block(BlockKind.POKEMON, "swampert"))), brain.duels, brain.pairCache)
        val v = own(request(pinsir), "swampert", b = b)
        assertEquals("swampert", v.slots!![v.place!!].speciesId)
    }

    @Test fun alreadyOnTheTeam() {
        val v = own(request(pinsir), "pinsirmega")
        assertTrue(v.impossible!!, "already on the team" in v.impossible!!)
        assertNull(v.slots)
    }

    @Test fun aGoodPokemonInTheWrongSpeedModeIsACatch() {
        val room = MetaBrainFixture.usualTeam("farigiraf", "torkoal", "incineroar", "sinistcha")
        val v = own(request(*room.toTypedArray()), "garchomp")
        assertEquals(OwnFit.CATCH, v.fit)
        assertTrue(v.catches.any { "Trick Room" in it.text })
    }

    @Test fun aPokemonThatDoesNothingIsRiskyAndStillAdded() {
        val v = own(request(pinsir), "caterpie".takeIf { it in brain.data.speciesById } ?: brain.roster.minBy { it.baseStats.total }.id)
        assertEquals(OwnFit.RISKY, v.fit)
        assertNotNull(v.slots)
        assertTrue(v.good.isNotEmpty())
    }

    @Test fun lockedPlacesStay() {
        val team = meganium.mapIndexed { i, s -> if (i == 5) s else s.copy(locks = SlotLocks(item = true)) }
        assertEquals(5, own(BuilderRequest(BuilderTask.BETTER, team), "sylveon").place)
        val all = own(BuilderRequest(BuilderTask.BETTER, team.map { it.copy(locks = SlotLocks(pokemon = true)) }), "sylveon")
        assertNotNull(all.impossible)
        // Chosen by hand it is allowed even when only sets may change.
        assertNotNull(own(BuilderRequest(BuilderTask.TUNE, meganium, limit = ChangeLimit.SETS), "sylveon").slots)
    }
}
