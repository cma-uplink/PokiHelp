package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.statsAt50
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeamToCalcTest {
    private val data = RealData.data
    private val chomp = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("protect", "earthquake", null, null))

    @Test fun fullSetCarriesOverAndStatsMatchTheEditor() {
        val side = slotToCalcSide(data, chomp)!!
        assertEquals("garchomp", side.speciesId)
        assertEquals("lifeorb", side.item)
        assertEquals(Nature.ADAMANT, side.nature)
        assertEquals("earthquake", side.moveId) // protect is status: the first supported move wins
        val calc = statsAt50(data.speciesById.getValue("garchomp").baseStats, side.sp, side.nature, data.rules.maxSpPerStat)
        assertEquals(slotStats(data, chomp), calc)
        assertEquals(Stats(185, 200, 115, 90, 105, 154), calc)
    }

    @Test fun intimidateIsNeverSentToTheAttacker() {
        assertEquals(false, slotToCalcSide(data, chomp.copy(ability = "intimidate"))!!.intimidate)
    }

    @Test fun spIsClampedToTheRules() {
        val side = slotToCalcSide(data, chomp.copy(sp = Stats(40, 40, 40, 0, 0, 0)))!!
        assertEquals(Stats(32, 32, 2, 0, 0, 0), side.sp) // 32 per stat, 66 total
    }

    @Test fun itemsCarryOverButNotMegaStonesAndEmptySlotIsNull() {
        assertEquals("leftovers", slotToCalcSide(data, chomp.copy(item = "leftovers"))!!.item)
        assertNull(slotToCalcSide(data, chomp.copy(item = "garchompite"))!!.item)
        assertEquals("roughskin", slotToCalcSide(data, chomp.copy(ability = "roughskin"))!!.ability)
        assertNull(slotToCalcSide(data, TeamSlot()))
    }
}
