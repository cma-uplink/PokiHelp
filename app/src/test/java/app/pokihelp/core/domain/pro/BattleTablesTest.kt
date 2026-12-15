package app.pokihelp.core.domain.pro

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleTablesTest {
    private val data = RealData.data
    private fun move(id: String) = data.movesById.getValue(id)
    private val chomp = data.speciesById.getValue("garchomp")
    private val field = FieldState(doubles = true)

    @Test fun tableIdsAreInTheData() {
        val ids = listOf(FAKE_OUT, TAILWIND, TRICK_ROOM, THUNDER_WAVE, "protect", "detect", "grassyglide") + SPEED_DROP_MOVES + CHOICE_ITEMS
        ids.forEach { assertTrue(it, it in data.movesById || it in data.itemsById) }
        // Champions lacks a few Triage moves; the table keeps them for when they arrive (missing ids never match).
        assertTrue(TRIAGE_MOVES.count { it in data.movesById } >= 15)
        assertTrue(TRIAGE_MOVES.all { it.matches(Regex("[a-z]+")) })
    }

    @Test fun priorityRules() {
        assertEquals(1, priorityOf(move("thunderwave"), "prankster", 100.0, Terrain.NONE))
        assertEquals(0, priorityOf(move("thunderwave"), "intimidate", 100.0, Terrain.NONE))
        assertEquals(0, priorityOf(move("shadowball"), "prankster", 100.0, Terrain.NONE)) // not a Status move
        assertEquals(1, priorityOf(move("bravebird"), "galewings", 100.0, Terrain.NONE))
        assertEquals(0, priorityOf(move("bravebird"), "galewings", 99.0, Terrain.NONE))
        assertEquals(3, priorityOf(move("drainpunch"), "triage", 50.0, Terrain.NONE))
        assertEquals(1, priorityOf(move("grassyglide"), null, 100.0, Terrain.GRASSY))
        assertEquals(0, priorityOf(move("grassyglide"), null, 100.0, Terrain.NONE))
        assertEquals(4, priorityOf(move("protect"), null, 100.0, Terrain.NONE))
    }

    private fun spe(item: String? = null, ability: String? = null, stage: Int = 0, tailwind: Boolean = false, para: Boolean = false, gone: Boolean = false, f: FieldState = field) =
        battleSpeed(data, chomp, Nature.JOLLY, Stats(0, 0, 0, 0, 0, 32), item, ability, stage, tailwind, para, gone, f)

    @Test fun speedOfABuild() {
        assertEquals(169, spe()) // base 102, +Spe nature, 32 SP
        assertEquals(253, spe(item = "choicescarf"))
        assertEquals(169, spe(item = "choicescarf", gone = true))
        assertEquals(338, spe(tailwind = true))
        assertEquals(84, spe(para = true))
        assertEquals(253, spe(stage = 1))
        assertEquals(112, spe(stage = -1))
        assertEquals(338, spe(ability = "swiftswim", f = field.copy(weather = Weather.RAIN)))
        assertEquals(169, spe(ability = "swiftswim"))
        assertEquals(338, spe(ability = "unburden", gone = true))
        assertEquals(169, spe(ability = "unburden"))
    }

    @Test fun aMegaSetUsesItsMegaOnlyOnceEvolved() {
        val y = SetGuess("charizardmegay", "charizarditey", "drought", Nature.TIMID, Stats(0, 0, 0, 32, 0, 32), false)
        assertEquals("charizard", formOf(data, y, mega = false)?.id)
        assertEquals("charizardmegay", formOf(data, y, mega = true)?.id)
        assertEquals(null, abilityAs(y, data.speciesById.getValue("charizard")))
        assertEquals("charizardmegay", theirSide(data, y, data.speciesById.getValue("charizardmegay"), 100.0).speciesId)
        assertEquals("charizarditey", theirSide(data, y, data.speciesById.getValue("charizardmegay"), 100.0).item)
    }
}
