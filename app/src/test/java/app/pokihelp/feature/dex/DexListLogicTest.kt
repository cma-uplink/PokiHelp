package app.pokihelp.feature.dex

import app.pokihelp.TestData
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.DexSort
import org.junit.Test
import org.junit.Assert.assertEquals

class DexListLogicTest {
    private val data = TestData.data()

    @Test fun `species hides upcoming and sorts by number`() {
        assertEquals(listOf("gardevoir", "garchomp", "garchompmega", "flabebe"), legalSpecies(data, DexFilters()).map { it.id })
    }

    @Test fun `species sorts by speed and filters by query and type`() {
        assertEquals("garchomp", legalSpecies(data, DexFilters(sort = DexSort.SPEED)).first().id)
        assertEquals(listOf("flabebe"), legalSpecies(data, DexFilters(query = "flabebe")).map { it.id })
        assertEquals(listOf("gardevoir"), legalSpecies(data, DexFilters(types = setOf("Psychic"))).map { it.id })
    }

    @Test fun `moves filter by type category and query`() {
        val moves = data.moves + Move("protect", "Protect", "Normal", "Status", 0, null, 10, 4, "self", "")
        assertEquals(listOf("earthquake", "garchompslash", "protect"), filterMoves(moves, DexFilters()).map { it.id })
        assertEquals(listOf("garchompslash"), filterMoves(moves, DexFilters(types = setOf("Dragon"))).map { it.id })
        assertEquals(listOf("protect"), filterMoves(moves, DexFilters(categories = setOf("Status"))).map { it.id })
        assertEquals(listOf("earthquake"), filterMoves(moves, DexFilters(query = "quake")).map { it.id })
    }

    @Test fun `abilities and items filter by name`() {
        assertEquals(1, filterAbilities(data.abilities, "PRESS").size)
        assertEquals(0, filterItems(data.items, "zzz").size)
    }

    @Test fun `learners and holders are legal only`() {
        assertEquals(listOf("garchomp"), legalLearners(data, "earthquake").map { it.id })
        assertEquals(listOf("gardevoir", "garchomp", "garchompmega", "flabebe").toSet(), legalHolders(data, "pressure").map { it.id }.toSet())
    }

    @Test fun `viewmodel toggles filters and clears query on tab switch`() {
        val vm = DexViewModel()
        vm.onQuery("a"); vm.onType("Fire"); vm.onType("Fire"); vm.onCategory("Status"); vm.onTab(DexTab.MOVES)
        assertEquals(DexFilters(tab = DexTab.MOVES, categories = setOf("Status")), vm.filters.value)
    }
}
