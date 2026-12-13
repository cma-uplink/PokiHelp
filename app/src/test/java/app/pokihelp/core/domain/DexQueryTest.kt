package app.pokihelp.core.domain

import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Test

class DexQueryTest {
    private val data = TestData.data()
    private fun ids(f: DexFilter, s: DexSort = DexSort.NUMBER, fav: Set<String> = emptySet()) =
        dexList(data, f, s, fav).map { it.id }

    @Test fun numberSortPutsBaseFormFirst() {
        assertEquals(listOf("gardevoir", "garchomp", "garchompmega", "darkraimega", "flabebe"), ids(DexFilter()))
    }

    @Test fun typeFilterRequiresAllSelectedTypes() {
        assertEquals(listOf("gardevoir", "flabebe"), ids(DexFilter(types = setOf("Fairy"))))
        assertEquals(listOf("gardevoir"), ids(DexFilter(types = setOf("Fairy", "Psychic"))))
    }

    @Test fun megaUpcomingFavorites() {
        assertEquals(listOf("garchompmega", "darkraimega"), ids(DexFilter(megaOnly = true)))
        assertEquals(listOf("darkraimega"), ids(DexFilter(upcomingOnly = true)))
        assertEquals(listOf("flabebe"), ids(DexFilter(favoritesOnly = true), fav = setOf("flabebe")))
    }

    @Test fun queryFilters() {
        assertEquals(listOf("garchomp", "garchompmega"), ids(DexFilter(query = "chomp")))
    }

    @Test fun sorts() {
        assertEquals("darkraimega", ids(DexFilter(), DexSort.BST).first())
        assertEquals("garchomp", ids(DexFilter(), DexSort.SPEED).first())
        assertEquals(listOf("darkraimega", "flabebe", "garchomp", "garchompmega", "gardevoir"), ids(DexFilter(), DexSort.NAME))
    }
}
