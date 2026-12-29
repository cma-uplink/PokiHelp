package app.pokihelp.feature.search

import app.pokihelp.RealData
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchQuery
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.search
import app.pokihelp.feature.dex.SEARCH_HINT
import app.pokihelp.feature.dex.SEARCH_TIPS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLogicTest {
    @Test fun anUnknownFilterStillExplainsItself() {
        val unknown = search("move:zzzzz", RealData.data) // no Pokémon, but the chip is there
        assertEquals(true, unknown.isEmpty); assertEquals(1, unknown.filters.size)
    }
    @Test fun pokemonComeByUsageWithTheFullNameFirst() {
        val data = RealData.data
        val ranks = mapOf("garchomp" to 7, "charizard" to 40, "machamp" to 3)
        assertEquals(listOf("machamp", "garchomp", "charizard"), searchEverything("ch", data, ranks).species.take(3).map { it.id })
        assertEquals("raichu", searchEverything("raichu", data, mapOf("raichumegax" to 1)).species.first().id)
        assertEquals("garchomp", searchEverything("garchmop", data, mapOf("incineroar" to 1)).species.first().id)
        assertEquals("incineroar", searchEverything("type:fire", data, mapOf("incineroar" to 1)).species.first().id)
    }
    /** Every real match is kept, so "Show all" and its number are right; far matches never fill more than the limit. */
    @Test fun realMatchesAreNotCut() {
        val r = searchEverything("ch", RealData.data, emptyMap())
        assertEquals(r.species.size, r.speciesTotal)
        val direct = RealData.data.moves.count { SearchQuery.of("ch").rank(it.name)?.let(::isDirect) == true }
        assertEquals(maxOf(SEARCH_GROUP_LIMIT, direct).coerceAtMost(maxOf(direct, r.moves.size)), r.moves.size)
        assertTrue(searchEverything("garchmop", RealData.data, emptyMap()).species.size <= SEARCH_GROUP_LIMIT)
    }
    @Test fun groupHeaderSpeaksLabelAndCount() = assertEquals("Pokémon, 20 of 64", groupSpoken("Pokémon", "20 of 64"))
    @Test fun tipsAreTheHintsWords() = assertEquals("Try: type:fire speed>100 move:protect ability:intimidate", SEARCH_HINT)
    @Test fun everyTipIsAKnownFilter() = (SEARCH_TIPS + SEARCH_EXAMPLES).forEach { tip ->
        val r = search(tip, RealData.data)
        assertFalse(tip, r.incomplete); assertTrue(tip, r.filters.isNotEmpty()); assertTrue(tip, r.filters.none { it is QueryFilter.Unknown }); assertFalse(tip, r.isEmpty)
    }
}
