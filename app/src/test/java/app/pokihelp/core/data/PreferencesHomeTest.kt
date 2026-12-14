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

    @Test fun lastCalcStartsEmptyAndPersists() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.lastCalc.first())
        p.setLastCalc("{\"a\":1}")
        assertEquals("{\"a\":1}", p.lastCalc.first())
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
}
