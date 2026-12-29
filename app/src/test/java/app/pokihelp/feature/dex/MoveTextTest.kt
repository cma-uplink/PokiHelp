package app.pokihelp.feature.dex

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveTextTest {
    private val data = RealData.data
    private fun move(id: String) = data.movesById.getValue(id)
    private val garchomp = data.speciesById.getValue("garchomp")

    @Test fun numbers() {
        assertEquals("100", powerText(move("earthquake")))
        assertEquals("—", powerText(move("protect")))
        assertEquals("—", accuracyText(move("protect")))
        assertEquals("95", accuracyText(move("rockslide")))
        assertEquals("+4", priorityText(4))
        assertEquals("0", priorityText(0))
        assertEquals("-3", priorityText(-3))
    }

    @Test fun everyTargetInTheDataHasALabel() {
        assertEquals("All adjacent", targetLabel("allAdjacent"))
        assertEquals("One adjacent Pokémon", targetLabel("normal"))
        assertEquals("User", targetLabel("self"))
        assertEquals("mystery", targetLabel("mystery"))
        data.moves.map { it.target }.distinct().forEach { assertNotEquals("no label for $it", it, targetLabel(it)) }
    }

    @Test fun notes() {
        assertTrue(spreadNote("allAdjacent")!!.contains("its ally too"))
        assertTrue(spreadNote("allAdjacentFoes")!!.contains("both foes"))
        assertNull(spreadNote("normal"))
        assertTrue("on Psychic Terrain" in spreadNote(move("expandingforce"))!!)
        assertEquals(spreadNote("allAdjacent"), spreadNote(move("earthquake")))
        // A status move has no power to lose.
        val status = data.moves.filter { it.category == "Status" }.mapNotNull(::spreadNote)
        assertTrue(status.isNotEmpty()); assertTrue(status.none { "75%" in it })
        assertTrue(data.moves.filter { it.category != "Status" && it.target.startsWith("allAdjacent") }.all { "75% power" in spreadNote(it)!! })
        assertNull(calcSupportNote(data, garchomp, move("scaleshot"))) // special moves are supported since Release B
        assertEquals("The Damage Calc doesn't support this move yet.", calcSupportNote(data, data.speciesById.getValue("machamp"), move("counter")))
        assertNull(calcSupportNote(data, data.speciesById.getValue("incineroar"), move("lowkick"))) // weight moves are supported now
        assertNull(calcSupportNote(data, garchomp, move("earthquake")))
        assertNull(calcSupportNote(data, garchomp, move("protect"))) // status moves never reach the calc
    }
}
