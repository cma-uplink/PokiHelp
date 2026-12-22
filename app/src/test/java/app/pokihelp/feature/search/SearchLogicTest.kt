package app.pokihelp.feature.search

import app.pokihelp.RealData
import app.pokihelp.core.domain.search
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.feature.dex.SEARCH_HINT
import app.pokihelp.feature.dex.SEARCH_TIPS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLogicTest {
    @Test fun groupCountShowsHowManyWereCut() {
        val r = search("type:fire", RealData.data)
        assertEquals("20 of ${r.speciesTotal}", speciesCountText(r))
        assertEquals("1", speciesCountText(search("garchomp", RealData.data).let { it.copy(species = it.species.take(1), speciesTotal = 1) }))
        // Only an unknown filter: no Pokémon, but the chip is still there to explain.
        val unknown = search("move:zzzzz", RealData.data)
        assertEquals(true, unknown.isEmpty); assertEquals(1, unknown.filters.size)
    }
    @Test fun groupHeaderSpeaksLabelAndCount() = assertEquals("Pokémon, 20 of 64", groupSpoken("Pokémon", "20 of 64"))
    @Test fun hintsGoLongestFirstAndEndOnSearch() { assertEquals("Search", SEARCH_HINTS.last()); assertEquals(SEARCH_HINTS.sortedByDescending { it.length }, SEARCH_HINTS) }
    @Test fun tipsAreTheHintsWords() = assertEquals("Try: type:fire speed>100 move:protect ability:intimidate", SEARCH_HINT)
    @Test fun everyTipIsAKnownFilter() = SEARCH_TIPS.forEach { tip ->
        val r = search(tip, RealData.data)
        assertFalse(tip, r.incomplete); assertTrue(tip, r.filters.isNotEmpty()); assertTrue(tip, r.filters.none { it is QueryFilter.Unknown }); assertFalse(tip, r.isEmpty)
    }
}
