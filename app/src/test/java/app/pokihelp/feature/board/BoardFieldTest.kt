package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stages, the side switches and the way from the Board to the Calc (V5): all of it goes through the calc's own engine. */
class BoardFieldTest {
    private val data = RealData.data
    private fun mon(species: String, ability: String, moves: List<String>) =
        BoardMon(Side(species, Nature.HARDY, Stats(0, 32, 0, 32, 0, 0), item = null, moveId = null, ability = ability), moves)

    private val chomp = mon("garchomp", "roughskin", listOf("earthquake", "dragonclaw", "dracometeor"))
    private val gambit = mon("kingambit", "pressure", listOf("ironhead", "foulplay"))
    private val duel = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to gambit)
    private fun max(mons: Map<Spot, BoardMon>, move: String, field: BoardField = BoardField(), from: Spot = Spot.YOU_1) = boardHits(data, mons, field, from, move).first().damage.max
    private fun edit(spot: Spot, change: (BoardMon) -> BoardMon) = duel + (spot to change(duel.getValue(spot)))

    @Test fun eachStageCountsForItsOwnStat() {
        val plain = max(duel, "dragonclaw")
        val special = max(duel, "dracometeor")
        assertTrue(max(edit(Spot.YOU_1) { it.withStage(Stat.ATK, 1) }, "dragonclaw") > plain)
        assertEquals(special, max(edit(Spot.YOU_1) { it.withStage(Stat.ATK, 1) }, "dracometeor"))
        assertTrue(max(edit(Spot.YOU_1) { it.withStage(Stat.SPA, 1) }, "dracometeor") > special)
        assertTrue(max(edit(Spot.FOE_1) { it.withStage(Stat.DEF, 1) }, "dragonclaw") < plain)
        assertEquals(special, max(edit(Spot.FOE_1) { it.withStage(Stat.DEF, 1) }, "dracometeor"))
        assertTrue(max(edit(Spot.FOE_1) { it.withStage(Stat.SPD, -1) }, "dracometeor") > special)
        // The target's Attack counts for Foul Play only, and there the user's own does not.
        val foul = max(duel, "foulplay", from = Spot.FOE_1)
        assertTrue(max(edit(Spot.YOU_1) { it.withStage(Stat.ATK, 2) }, "foulplay", from = Spot.FOE_1) > foul)
        assertEquals(foul, max(edit(Spot.FOE_1) { it.withStage(Stat.ATK, 2) }, "foulplay", from = Spot.FOE_1))
        assertEquals(6, chomp.withStage(Stat.DEF, 9).stage(Stat.DEF))
    }

    @Test fun eachSwitchWorksOnItsOwnSide() {
        val plain = max(duel, "dragonclaw")
        assertTrue(max(duel, "dragonclaw", BoardField(myHelpingHand = true)) > plain)
        assertEquals(plain, max(duel, "dragonclaw", BoardField(foeHelpingHand = true)))
        assertTrue(max(duel, "dragonclaw", BoardField(foeFriendGuard = true)) < plain)
        assertEquals(plain, max(duel, "dragonclaw", BoardField(myFriendGuard = true)))
        assertTrue(max(duel, "dragonclaw", BoardField(foeAuroraVeil = true)) < plain)
        assertEquals(plain, max(duel, "dragonclaw", BoardField(myAuroraVeil = true)))
        assertTrue(max(duel, "dragonclaw", BoardField(crit = true)) > plain)
        // Auras and Ruins for everyone, by hand.
        assertTrue(max(duel, "dragonclaw", BoardField(fieldAbilities = setOf("swordofruin"))) > plain)
        assertEquals(plain, max(duel, "dragonclaw", BoardField(fieldAbilities = setOf("hugepower"))))
    }

    @Test fun theCalcGetsTheSameQuestion() {
        val mons = edit(Spot.YOU_1) { it.withStage(Stat.ATK, 1).let { m -> m.copy(side = m.side.copy(hpPercent = 40, status = Status.BURN)) } }
        val field = BoardField(weather = Weather.RAIN, foeReflect = true, myHelpingHand = true)
        val inputs = boardCalcInputs(data, mons, field, Spot.YOU_1, "dragonclaw")!!
        assertEquals("garchomp" to "kingambit", inputs.attacker.speciesId to inputs.defender.speciesId)
        assertEquals("dragonclaw", inputs.attacker.moveId)
        assertEquals(boardHits(data, mons, field, Spot.YOU_1, "dragonclaw").single().damage.hits.map { it.rolls }, damageOf(data, inputs).hits.map { it.rolls })
        assertNull(boardCalcInputs(data, mons, field, Spot.YOU_2, "dragonclaw"))
        assertNull(boardCalcInputs(data, mapOf(Spot.YOU_1 to chomp), field, Spot.YOU_1, "dragonclaw"))
    }

    @Test fun anIntimidateGoesToTheCalcAsAStage() {
        val mons = mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to mon("incineroar", "intimidate", listOf("flareblitz")))
        val inputs = boardCalcInputs(data, mons, BoardField(), Spot.YOU_1, "dragonclaw")!!
        assertEquals(-1, inputs.attacker.boost)
        assertEquals(boardHits(data, mons, BoardField(), Spot.YOU_1, "dragonclaw").single().damage.hits.map { it.rolls }, damageOf(data, inputs).hits.map { it.rolls })
    }

    @Test fun theBoardSaysWhenTheCalcLeavesStagesBehind() {
        fun loses(mons: Map<Spot, BoardMon>, move: String, from: Spot = Spot.YOU_1) = losesStages(data, mons, BoardField(), from, data.movesById.getValue(move))
        assertFalse(loses(duel, "dragonclaw"))
        val guarded = edit(Spot.FOE_1) { it.withStage(Stat.DEF, 1) }
        assertTrue(loses(guarded, "dragonclaw"))
        assertFalse("a special move doesn't meet Defense", loses(guarded, "dracometeor"))
        assertTrue(loses(edit(Spot.FOE_1) { it.withStage(Stat.SPD, 1) }, "dracometeor"))
        assertFalse(loses(edit(Spot.FOE_1) { it.withStage(Stat.SPE, 1) }, "dragonclaw"))
        // Foul Play hits with the target's Attack.
        val strong = edit(Spot.YOU_1) { it.withStage(Stat.ATK, 2) }
        assertTrue(loses(strong, "foulplay", Spot.FOE_1))
        assertFalse(loses(strong, "ironhead", Spot.FOE_1))
    }

    @Test fun weatherBallShowsTheTypeItHas() {
        val ball = data.movesById.getValue("weatherball")
        val mons = mapOf(Spot.YOU_1 to mon("pelipper", "drizzle", listOf("weatherball")), Spot.FOE_1 to gambit)
        val wet = boardMove(data, mons, BoardField(weather = Weather.RAIN), Spot.YOU_1, ball)
        assertEquals("Water" to ball.power * 2, wet.type to wet.power)
        assertEquals(ball, boardMove(data, mons, BoardField(), Spot.YOU_1, ball))
        // Cloud Nine on the board: no weather, a Normal move.
        assertEquals(ball, boardMove(data, mons + (Spot.FOE_2 to mon("altaria", "cloudnine", listOf("dragonclaw"))), BoardField(weather = Weather.RAIN), Spot.YOU_1, ball))
        val quake = data.movesById.getValue("earthquake")
        assertEquals(quake, boardMove(data, duel, BoardField(weather = Weather.RAIN), Spot.YOU_1, quake))
    }

    @Test fun aChangedSetKeepsWhatHappenedInTheGame() {
        val hurt = chomp.withStage(Stat.DEF, -1).let { it.copy(move = "earthquake", side = it.side.copy(hpPercent = 38, status = Status.BURN)) }
        val slot = boardSlot(data, hurt)
        assertEquals(listOf("earthquake", "dragonclaw", "dracometeor", null), slot.moves)
        val next = withSet(data, hurt, slot.copy(item = "lifeorb", moves = listOf("earthquake", "protect", null, null)), hurt)
        assertEquals("lifeorb", next.side.item)
        assertEquals(listOf("earthquake", "protect"), next.moves)
        assertEquals(listOf<Any?>(38, Status.BURN, -1, "earthquake", EDITED_SET), listOf(next.side.hpPercent, next.side.status, next.defStage, next.move, next.source))
        assertNull(withSet(data, hurt, slot.copy(moves = listOf("protect", null, null, null)), hurt).move)
        assertEquals(hurt, withSet(data, next, null, hurt)) // back to the set it had
    }
}
