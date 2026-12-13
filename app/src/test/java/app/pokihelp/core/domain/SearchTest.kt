package app.pokihelp.core.domain

import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val data = TestData.data()

    @Test fun normalizeStripsAccentsAndPunctuation() {
        assertEquals("flabebe", normalizeForSearch("Flabébé"))
        assertEquals("mrmime", normalizeForSearch("Mr. Mime"))
    }

    @Test fun accentInsensitive() {
        assertEquals(listOf("flabebe"), search("flabe", data).species.map { it.id })
    }

    @Test fun exactThenPrefixThenSubstring() {
        val ids = search("garchomp", data).species.map { it.id }
        assertEquals(listOf("garchomp", "garchompmega"), ids)
        assertEquals(listOf("garchompslash"), search("slash", data).moves.map { it.id })
    }

    @Test fun searchesAllGroups() {
        val r = search("garchomp", data)
        assertEquals(listOf("garchompite"), r.items.map { it.id })
        assertTrue(search("pressure", data).abilities.isNotEmpty())
    }

    @Test fun blankQueryIsEmpty() {
        assertTrue(search("  ", data).isEmpty)
    }
}
