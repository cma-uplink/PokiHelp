package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.Nature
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
        assertEquals("Garchomp into Incineroar", rows.single().title)
        assertEquals("Life Orb Adamant vs Sitrus Impish", rows.single().subtitle)
        assertEquals(emptyList<SavedCalcRow>(), savedRows(null, data))
    }

    @Test fun rowsShowTheHit() {
        val row = savedRows(SavedCalcList(listOf(entry("a"))), data).single()
        assertEquals("46.5\u201355.4%", row.range)
        assertEquals("7.8% 2HKO", row.ko)
        // Recent calcs name the move: the same two Pok\u00e9mon can stand there more than once.
        assertEquals("Garchomp Earthquake into Incineroar", savedRows(SavedCalcList(listOf(entry("a"))), data, recent = true).single().title)
        // A Mega's own stone is in its name already; no item is left out.
        val zard = withSpecies(inputs.defender, data.speciesById.getValue("charizardmegay"), data).copy(nature = Nature.TIMID)
        assertEquals("Adamant vs Timid", calcSubtitle(inputs.copy(attacker = inputs.attacker.copy(item = null), defender = zard), data))
        assertEquals("Scarf Adamant vs Sitrus Impish", calcSubtitle(inputs.copy(attacker = inputs.attacker.copy(item = "choicescarf")), data))
    }

    @Test fun aSavedCalcCanHaveItsOwnName() {
        val list = SavedCalcList(listOf(entry("a"), entry("b", inputs.copy(trickRoom = true))))
        val named = renamed(list, "a", "  Ground check ")!!
        val back = decodeSavedCalcs(encodeSavedCalcs(named))!!
        assertEquals(listOf("Ground check", "Garchomp into Incineroar"), savedRows(back, data).map { it.title })
        assertEquals(listOf(true, false), savedRows(back, data).map { it.named })
        assertEquals("Garchomp into Incineroar", savedRows(renamed(back, "a", " "), data).first().title)
        assertNull(renamed(list, "gone", "x"))
        // Calcs saved before 0.51 have no name and open as they were.
        val old = encodeSavedCalcs(list).replace(",\"name\":null", "")
        assertEquals(false, "\"name\"" in old)
        assertEquals(list, decodeSavedCalcs(old))
    }
}
