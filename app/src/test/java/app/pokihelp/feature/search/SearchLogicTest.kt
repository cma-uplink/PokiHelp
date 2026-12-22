package app.pokihelp.feature.search

import app.pokihelp.RealData
import app.pokihelp.core.domain.search
import org.junit.Assert.assertEquals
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
}
