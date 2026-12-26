package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The calc says why a priority move fails (owner 2026-12-26): the Defender's ally Armor Tail chip and Psychic Terrain. */
class PriorityBlockCalcTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)
    private val d = defaultInputs(data)
    private val doubles = d.field.copy(doubles = true)
    private fun attack(field: Field, species: String = "incineroar", move: String = "fakeout", ability: String? = null, hp: Int = 100) =
        buildState(d.copy(attacker = withSpecies(d.attacker, species(species), data).copy(moveId = move, ability = ability, hpPercent = hp), field = field), data)

    @Test fun theDefendersAllyChipBlocksFakeOutAndTheSentenceSaysWhy() {
        val s = attack(doubles.copy(fieldAbilities = setOf("armortail")))
        assertEquals(0.0, s.result.effectiveness, 0.0)
        assertEquals("Fake Out is blocked by Armor Tail (ally): it can't hit Incineroar first.", s.sentence)
        assertTrue(fieldSummary(doubles.copy(fieldAbilities = setOf("armortail")), tailwind = false).endsWith("Armor Tail (defender's ally)"))
        // Singles has no ally; a Mold Breaker user ignores it; a move without priority hits.
        assertTrue(attack(doubles.copy(doubles = false, fieldAbilities = setOf("armortail"))).result.max > 0)
        assertTrue(attack(doubles.copy(fieldAbilities = setOf("armortail")), ability = "moldbreaker").result.max > 0)
        assertTrue(attack(doubles.copy(fieldAbilities = setOf("armortail")), move = "flareblitz").result.max > 0)
    }

    @Test fun psychicTerrainBlocksPriorityOnTheGround() {
        val s = attack(doubles.copy(terrain = Terrain.PSYCHIC))
        assertEquals("Fake Out is blocked by Psychic Terrain: it can't hit Incineroar first.", s.sentence)
    }

    @Test fun theSpeedLineCountsGaleWingsAtFullHpOnly() {
        assertEquals("Talonflame first · priority", attack(doubles, "talonflame", "bravebird", "galewings").speedLine)
        assertTrue(!attack(doubles, "talonflame", "bravebird", "galewings", hp = 50).speedLine.endsWith("priority"))
    }
}
