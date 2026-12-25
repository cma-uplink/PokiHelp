package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Intimidate on the board: each Intimidate user across the field lowers Attack once, as the target's ability takes it. */
class BoardIntimidateTest {
    private val data = RealData.data

    private fun mon(species: String, ability: String, moves: List<String> = emptyList()) =
        BoardMon(Side(species, Nature.ADAMANT, Stats(0, 32, 0, 0, 0, 0), item = null, moveId = null, ability = ability), moves)

    private val chomp = mon("garchomp", "roughskin", listOf("dragonclaw", "rockslide", "earthquake", "protect"))
    private val roar = mon("incineroar", "intimidate", listOf("fakeout", "flareblitz"))
    private val gyara = mon("gyarados", "intimidate", listOf("waterfall"))
    private val ttar = mon("tyranitar", "unnerve", listOf("rockslide"))

    @Test fun oneIntimidateLowersBothFoesOnce() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.YOU_2 to ttar, Spot.FOE_1 to roar, Spot.FOE_2 to ttar)
        assertEquals(1, intimidatesOn(data, mons, BoardField(), Spot.YOU_1))
        assertEquals(mapOf(Stat.ATK to -1), intimidateStages(data, mons, BoardField(), Spot.YOU_1))
        assertEquals(mapOf(Stat.ATK to -1), intimidateStages(data, mons, BoardField(), Spot.YOU_2))
        assertEquals("Intimidate: Attack −1", intimidateNote(data, mons, BoardField(), Spot.YOU_1))
        // Its own side is not touched.
        assertEquals(0, intimidatesOn(data, mons, BoardField(), Spot.FOE_2))
        assertNull(intimidateNote(data, mons, BoardField(), Spot.FOE_2))
    }

    @Test fun twoIntimidateUsersLowerItTwice() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar, Spot.FOE_2 to gyara)
        assertEquals(mapOf(Stat.ATK to -2), intimidateStages(data, mons, BoardField(), Spot.YOU_1))
        assertEquals("Intimidate ×2: Attack −2", intimidateNote(data, mons, BoardField(), Spot.YOU_1))
    }

    @Test fun blockersAndReactorsAsTheCalcModelsThem() {
        val gross = mon("metagross", "clearbody", listOf("ironhead"))
        val blocked = mapOf(Spot.YOU_1 to gross, Spot.FOE_1 to roar)
        assertEquals(emptyMap<Stat, Int>(), intimidateStages(data, blocked, BoardField(), Spot.YOU_1))
        assertEquals("Intimidate: blocked by Clear Body", intimidateNote(data, blocked, BoardField(), Spot.YOU_1))
        val gambit = mapOf(Spot.YOU_1 to mon("kingambit", "defiant", listOf("kowtowcleave")), Spot.FOE_1 to roar)
        assertEquals(mapOf(Stat.ATK to 1), intimidateStages(data, gambit, BoardField(), Spot.YOU_1))
        assertEquals("Intimidate: Attack +1 (Defiant)", intimidateNote(data, gambit, BoardField(), Spot.YOU_1))
        val milotic = mapOf(Spot.YOU_1 to mon("milotic", "competitive", listOf("scald")), Spot.FOE_1 to roar)
        assertEquals("Intimidate: Attack −1, Sp. Atk +2 (Competitive)", intimidateNote(data, milotic, BoardField(), Spot.YOU_1))
    }

    @Test fun theSwitchTurnsItOff() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar)
        val off = BoardField(autoIntimidate = false)
        assertEquals(0, intimidatesOn(data, mons, off, Spot.YOU_1))
        assertNull(intimidateNote(data, mons, off, Spot.YOU_1))
        val plain = boardHits(data, mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to ttar), off, Spot.YOU_1, "dragonclaw").single()
        val withRoar = boardHits(data, mons, off, Spot.YOU_1, "dragonclaw").single()
        assertEquals(calc(chomp.side, "dragonclaw", roar.side).hits.map { it.rolls }, withRoar.damage.hits.map { it.rolls })
        assertNotEquals(plain.damage.max, 0)
    }

    private fun calc(attacker: Side, move: String, defender: Side) =
        damageOf(data, CalcInputs(attacker.copy(moveId = move), defender.copy(intimidate = false), Field(doubles = true)))

    @Test fun theDamageTakesTheDrop() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar)
        val hit = boardHits(data, mons, BoardField(), Spot.YOU_1, "dragonclaw").single()
        // As the calc with Garchomp at Attack −1.
        assertEquals(calc(chomp.side.copy(boost = -1), "dragonclaw", roar.side).hits.map { it.rolls }, hit.damage.hits.map { it.rolls })
        // The manual stage adds on top: +1 by hand and −1 from Intimidate is the plain hit.
        val plusOne = mons + (Spot.YOU_1 to chomp.copy(side = chomp.side.copy(boost = 1)))
        assertEquals(calc(chomp.side, "dragonclaw", roar.side).hits.map { it.rolls }, boardHits(data, plusOne, BoardField(), Spot.YOU_1, "dragonclaw").single().damage.hits.map { it.rolls })
        // Incineroar's own Fake Out is not lowered by its own Intimidate.
        val back = boardHits(data, mons, BoardField(), Spot.FOE_1, "flareblitz").single()
        assertEquals(calc(roar.side, "flareblitz", chomp.side).hits.map { it.rolls }, back.damage.hits.map { it.rolls })
    }

    // --- One target or spread ---

    @Test fun captionTellsOneTargetFromASpread() {
        val two = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar, Spot.FOE_2 to ttar)
        fun caption(mons: Map<Spot, BoardMon>, move: String) = hitsCaption(data.movesById.getValue(move), boardHits(data, mons, BoardField(), Spot.YOU_1, move))
        assertEquals(ONE_TARGET, caption(two, "dragonclaw"))
        assertEquals("One target: pick who in battle", ONE_TARGET)
        assertEquals("Hits 2: ×0.75 each", caption(two, "rockslide"))
        // One foe: nothing to pick, nothing to say.
        val one = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar)
        assertNull(caption(one, "dragonclaw"))
        assertNull(caption(one, "rockslide"))
        // A move that picks its target at random says so.
        val thrash = data.movesById.getValue("outrage")
        assertEquals("One target, at random", hitsCaption(thrash, boardHits(data, two, BoardField(), Spot.YOU_1, "outrage")))
    }
}
