package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Board: the target's partner's Armor Tail stops priority moves into it (owner 2026-12-26). */
class PriorityBlockBoardTest {
    private val data = RealData.data
    private fun mon(species: String, ability: String, vararg moves: String) =
        BoardMon(Side(species, Nature.ADAMANT, Stats(0, 32, 0, 0, 0, 0), item = null, moveId = null, ability = ability), moves.toList(), move = moves.firstOrNull())
    private val roar = mon("incineroar", "blaze", "fakeout")
    private val ttar = mon("tyranitar", "unnerve", "rockslide")
    private val giraf = mon("farigiraf", "armortail", "psychic")
    private val chomp = mon("garchomp", "roughskin", "earthquake")

    @Test fun fakeOutIsBlockedOnBothFoesBesideArmorTail() {
        val hits = boardHits(data, mapOf(Spot.YOU_1 to roar, Spot.YOU_2 to chomp, Spot.FOE_1 to ttar, Spot.FOE_2 to giraf), BoardField(), Spot.YOU_1, "fakeout")
        val onTtar = hits.single { it.target == Spot.FOE_1 }
        assertEquals("ally:armortail", onTtar.damage.hits.first().blockedBy)
        assertEquals("Blocked", koWord(onTtar))
        assertEquals("armortail", hits.single { it.target == Spot.FOE_2 }.damage.hits.first().blockedBy)
    }

    @Test fun yourOwnPartnersArmorTailNeverBlocksYourMove() {
        val hits = boardHits(data, mapOf(Spot.YOU_1 to roar, Spot.YOU_2 to giraf, Spot.FOE_1 to ttar, Spot.FOE_2 to chomp), BoardField(), Spot.YOU_1, "fakeout")
        hits.forEach { h -> assertNull(h.damage.hits.first().blockedBy); assertTrue(h.damage.max > 0) }
    }
}
