package app.pokihelp.core.domain

import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun typosRankAfterDirectMatches() {
        assertEquals(listOf("garchomp", "garchompmega"), search("garchmp", data).species.map { it.id })
        assertEquals(listOf("earthquake"), search("earthqake", data).moves.map { it.id })
    }

    @Test fun filteredSearchShowsPokemonOnlyWithItsFilters() {
        val r = search("type:ground spe>100", data)
        assertEquals(listOf("garchomp"), r.species.map { it.id })
        assertTrue(r.moves.isEmpty() && r.abilities.isEmpty() && r.items.isEmpty())
        assertEquals(2, r.filters.size)
    }

    @Test fun onlyUnknownFiltersAndNoTextFindNothingButKeepTheChip() {
        val r = search("move:zzzzz", data)
        assertTrue(r.isEmpty)
        assertEquals(listOf("Unknown move: zzzzz"), r.filters.map { it.label })
        assertFalse(r.incomplete)
    }

    @Test fun halfTypedFiltersAreIncompleteNotEmpty() {
        assertTrue(search("spe >", data).incomplete)
        assertTrue(search("type:", data).incomplete)
        assertFalse(search("garchomp spe >", data).incomplete)
    }

    @Test fun filteredSearchListsDexPokemonStrongestFirstWithTheTrueCount() {
        val r = search("type:fire", app.pokihelp.RealData.data)
        assertEquals(20, r.species.size)
        assertTrue(r.speciesTotal > 20)
        assertTrue(r.species.all { it.inDex && "Fire" in it.types })
        assertEquals(r.species.map { it.baseStats.total }.sortedDescending(), r.species.map { it.baseStats.total })
        // Upcoming species never show, even when they match.
        assertTrue(search("type:dark", data).species.none { it.id == "darkraimega" })
    }
}
