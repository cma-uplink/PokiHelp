package app.pokihelp.feature.calc

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedCalcsTest {
    private val data = RealData.data
    private val inputs = defaultInputs(data)
    private fun entry(id: String, i: CalcInputs = inputs) = SavedCalc(id, 1L, i)

    @Test fun roundTripKeepsUnreadableEntries() {
        val raw = "[{\"broken\":true}," + encodeSavedCalcs(SavedCalcList(listOf(entry("a")))).removePrefix("[")
        val list = decodeSavedCalcs(raw)!!
        assertEquals(listOf(entry("a")), list.entries)
        assertEquals(1, list.unreadable.size)
        assertEquals(list, decodeSavedCalcs(encodeSavedCalcs(list)))
    }

    @Test fun notAnArrayIsNullAndNothingIsEmpty() {
        assertNull(decodeSavedCalcs("{}"))
        assertNull(decodeSavedCalcs("garbage"))
        assertEquals(SavedCalcList(), decodeSavedCalcs(null))
    }

    @Test fun addSavedRefusesDuplicatesAndAFullList() {
        val (one, first) = addSaved(SavedCalcList(), entry("a"))
        assertEquals(SaveOutcome.SAVED, first)
        assertEquals(SaveOutcome.DUPLICATE, addSaved(one, entry("b")).second)
        val other = inputs.copy(trickRoom = true)
        val (two, _) = addSaved(one, entry("b", other))
        assertEquals(listOf("b", "a"), two.entries.map { it.id }) // newest first
        val full = SavedCalcList(List(MAX_SAVED_CALCS) { entry("x$it") })
        assertEquals(SaveOutcome.FULL, addSaved(full, entry("new", other)).second)
    }

    @Test fun historyKeepsOneEntryPerMatchupAndCaps() {
        var h = SavedCalcList()
        h = pushHistory(h, entry("1"))
        h = pushHistory(h, entry("2", inputs.copy(attacker = inputs.attacker.copy(boost = 2))))
        assertEquals(listOf("2"), h.entries.map { it.id })
        h = pushHistory(h, entry("3", inputs.copy(attacker = inputs.attacker.copy(moveId = "dragonclaw"))))
        assertEquals(listOf("3", "2"), h.entries.map { it.id })
        repeat(40) { n -> h = pushHistory(h, entry("d$n", inputs.copy(defender = inputs.defender.copy(speciesId = data.species[n].id)))) }
        assertEquals(MAX_HISTORY, h.entries.size)
    }

    @Test fun rowsHideCalcsTheDataLostAndReadPlainly() {
        val gone = entry("gone", inputs.copy(defender = inputs.defender.copy(speciesId = "notamon")))
        val rows = savedRows(SavedCalcList(listOf(entry("a"), gone)), data)
        assertEquals(listOf("a"), rows.map { it.id })
        assertEquals("Garchomp Earthquake vs Incineroar", rows.single().title)
        assertEquals("Adamant \u00b7 Life Orb \u2192 Impish \u00b7 Sitrus Berry", rows.single().subtitle)
        assertEquals(emptyList<SavedCalcRow>(), savedRows(null, data))
    }

    @Test fun rowsCarryTheAttackerSprite() {
        val row = savedRows(SavedCalcList(listOf(entry("a"))), data).single()
        assertEquals(data.speciesById.getValue("garchomp").spriteId, row.spriteId)
        assertEquals("dragon", row.type)
    }
}
