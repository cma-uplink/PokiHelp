package app.pokihelp.core.data

import app.pokihelp.MemoryPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferencesHomeTest {
    @Test fun pushRecentPutsNewestFirstWithoutDuplicates() {
        assertEquals(listOf("x"), pushRecent(emptyList(), "x"))
        assertEquals(listOf("b", "a"), pushRecent(listOf("a"), "b"))
        assertEquals(listOf("a", "b"), pushRecent(listOf("b", "a"), "a"))
    }

    @Test fun pushRecentCapsTheList() {
        val ten = (1..10).map { "s$it" }
        assertEquals(listOf("new") + ten.take(9), pushRecent(ten, "new"))
        assertEquals(listOf("d", "a", "b"), pushRecent(listOf("a", "b", "c"), "d", cap = 3))
    }

    @Test fun recentsPersistNewestFirst() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertEquals(emptyList<String>(), p.recentSpecies.first())
        p.addRecent("garchomp")
        p.addRecent("incineroar")
        p.addRecent("garchomp")
        assertEquals(listOf("garchomp", "incineroar"), p.recentSpecies.first())
    }

    @Test fun shinySpeciesAreSavedBackedUpAndMerged() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertEquals(emptySet<String>(), p.shinySpecies.first())
        p.setShinySpecies("garchomp", true)
        assertEquals(setOf("garchomp"), p.backup()!!.shinySpecies)
        assertEquals(1, p.restore(emptySet(), emptyMap(), setOf("golurk"))!!.shiny)
        assertEquals(setOf("garchomp", "golurk"), p.shinySpecies.first())
        p.setShinySpecies("garchomp", false)
        assertEquals(setOf("golurk"), p.shinySpecies.first())
    }

    @Test fun lastCalcStartsEmptyAndPersists() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.lastCalc.first())
        p.setLastCalc("{\"a\":1}")
        assertEquals("{\"a\":1}", p.lastCalc.first())
    }

    @Test fun lastBoardStartsEmptyAndPersists() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.lastBoard.first())
        p.setLastBoard("{\"mons\":[]}")
        assertEquals("{\"mons\":[]}", p.lastBoard.first())
    }

    @Test fun eachTeamKeepsItsOwnTab() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.teamTab("a"))
        p.setTeamTab("a", "SPEED")
        p.setTeamTab("b", "DAMAGE")
        p.setTeamTab("a", "THREATS")
        assertEquals("THREATS", p.teamTab("a"))
        assertEquals("DAMAGE", p.teamTab("b"))
    }

    @Test fun savedCalcsAndHistoryUpdateInOneEdit() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.savedCalcs.first())
        p.updateSavedCalcs { (it ?: "") + "a" }
        p.updateSavedCalcs { (it ?: "") + "b" }
        assertEquals("ab", p.savedCalcs.first())
        p.updateSavedCalcs { null } // null leaves the value alone
        assertEquals("ab", p.savedCalcs.first())
        assertNull(p.calcHistory.first())
        p.updateCalcHistory { "[]" }
        assertEquals("[]", p.calcHistory.first())
    }

    @Test fun recentSearchesKeepEightNewestFirstAndClear() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertEquals(emptyList<String>(), p.recentSearches.first())
        (1..9).forEach { p.addRecentSearch("q$it") }
        p.addRecentSearch("  type:fire   spe>100 ")
        p.addRecentSearch("   ") // blank is ignored
        p.addRecentSearch("q9")
        assertEquals(listOf("q9", "type:fire spe>100", "q8", "q7", "q6", "q5", "q4", "q3"), p.recentSearches.first())
        p.addRecentSearch("Q8") // same search, other case: moves up with the new spelling
        assertEquals(listOf("Q8", "q9", "type:fire spe>100"), p.recentSearches.first().take(3))
        assertEquals(1, p.recentSearches.first().count { it.equals("q8", ignoreCase = true) })
        p.clearRecentSearches()
        assertEquals(emptyList<String>(), p.recentSearches.first())
    }
}
