package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Owner 2026-12-26: picking base Camerupt in the calc stayed Mega Camerupt. Its most used set holds Cameruptite, and a base form
 * holding its own stone becomes the Mega, so the base form could never be picked. A base form picked by hand stays the base form.
 */
class CalcBaseFormTest {
    private val data = RealData.data
    private val camerupt = data.speciesById.getValue("camerupt")
    private val stone = data.speciesById.getValue("cameruptmega").megaItem!!

    @Test fun pickingTheBaseFormKeepsItAndTakesTheNextItemThatIsNotItsStone() {
        val fmt = format(mon("camerupt", 1, 0.3, null, items = listOf(Share(stone, 0.7), Share("sitrusberry", 0.2), Share("lifeorb", 0.1))))
        val side = newSpeciesSide(data, defaultInputs(data).attacker, camerupt, fmt)
        assertEquals("camerupt", side.speciesId)
        assertEquals("sitrusberry", side.item)
    }

    @Test fun withOnlyTheStoneInItsSetsTheBaseFormHoldsNothing() {
        val fmt = format(mon("camerupt", 1, 0.3, null, items = listOf(Share(stone, 1.0))))
        val side = newSpeciesSide(data, defaultInputs(data).defender, camerupt, fmt)
        assertEquals("camerupt", side.speciesId)
        assertNull(side.item)
    }

    @Test fun aPastedSetHoldingTheStoneStillBecomesTheMega() {
        val slot = app.pokihelp.core.data.TeamSlot(speciesId = "camerupt", item = stone)
        val side = calcSideFromSlot(data, slot)!!
        assertEquals(true, data.speciesById.getValue(side.speciesId).isMega)
    }
}
