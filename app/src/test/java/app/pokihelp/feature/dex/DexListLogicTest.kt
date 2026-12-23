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
        assertEquals(listOf("gardevoir"), legalSpecies(data, DexFilters(pokemonTypes = listOf("Psychic"))).map { it.id })
    }

    @Test fun `moves filter by type category and query`() {
        val moves = data.moves + Move("protect", "Protect", "Normal", "Status", 0, null, 10, 4, "self", "")
        assertEquals(listOf("earthquake", "garchompslash", "protect"), filterMoves(moves, DexFilters()).map { it.id })
        assertEquals(listOf("garchompslash"), filterMoves(moves, DexFilters(moveTypes = setOf("Dragon"))).map { it.id })
        assertEquals(listOf("protect"), filterMoves(moves, DexFilters(categories = setOf("Status"))).map { it.id })
        assertEquals(listOf("earthquake"), filterMoves(moves, DexFilters(query = "quake")).map { it.id })
    }

    @Test fun `abilities and items filter by name`() {
        assertEquals(1, filterAbilities(data.abilities, "PRESS").size)
        assertEquals(0, filterItems(data.items, "zzz").size)
    }

    @Test fun `learners and holders are legal only`() {
        assertEquals(listOf("garchomp"), legalLearners(data, "earthquake").map { it.id })
        assertEquals(listOf("gardevoir", "garchomp", "garchompmega", "flabebe").toSet(), legalHolders(data, "pressure").map { it.first.id }.toSet())
    }

    @Test fun `rows follow the tab even when the query is empty`() {
        val pokemon = dexRows(data, DexFilters())
        assertEquals(4, pokemon.species.size)
        val moves = dexRows(data, DexFilters(tab = DexTab.MOVES))
        assertEquals(0, moves.species.size); assertEquals(2, moves.moves.size)
        assertEquals(1, dexRows(data, DexFilters(tab = DexTab.ABILITIES)).abilities.size)
        assertEquals(1, dexRows(data, DexFilters(tab = DexTab.ITEMS)).items.size)
    }

    @Test fun `pokemon types are capped at two and moves keep their own set`() {
        assertEquals(listOf("Water", "Grass"), listOf("Fire", "Water").toggleType("Grass"))
        val vm = DexViewModel()
        vm.onTypes(setOf("Water", "Fire", "Grass")); assertEquals(listOf("Fire", "Water"), vm.filters.value.pokemonTypes)
        vm.onTypes(setOf("Fire")); vm.onTab(DexTab.MOVES); vm.onTypes(setOf("Water", "Ice"))
        assertEquals(listOf("Fire"), vm.filters.value.pokemonTypes)
        assertEquals(setOf("Water", "Ice"), vm.filters.value.moveTypes)
    }

    @Test fun `viewmodel clears query on tab switch and toggles categories`() {
        val vm = DexViewModel()
        vm.onQuery("a"); vm.onCategory("Status"); vm.onCategory("Special"); vm.onCategory("Special"); vm.onTab(DexTab.MOVES)
        val aside = mapOf(DexTab.POKEMON to "a") // the Pokémon query (and its filter chips) waits for the tab
        assertEquals(DexFilters(tab = DexTab.MOVES, categories = setOf("Status"), savedQueries = aside), vm.filters.value)
        vm.onQuery("x"); vm.clearFilters()
        assertEquals(DexFilters(tab = DexTab.MOVES, savedQueries = aside), vm.filters.value)
        vm.onQuery("quake"); vm.onTab(DexTab.POKEMON)
        assertEquals("a", vm.filters.value.query)
        assertEquals(mapOf(DexTab.MOVES to "quake"), vm.filters.value.savedQueries)
    }

    @Test fun `typo matches follow direct matches and query filters apply`() {
        assertEquals(listOf("garchomp", "garchompmega"), legalSpecies(data, DexFilters(query = "garchmp")).map { it.id })
        // Direct matches keep the chosen sort (Speed: Garchomp 102 before the Mega's 92).
        assertEquals(listOf("garchomp", "garchompmega"), legalSpecies(data, DexFilters(query = "gar", sort = DexSort.SPEED)).filter { it.id.startsWith("garchomp") }.map { it.id })
        assertEquals(listOf("garchompmega"), legalSpecies(data, DexFilters(query = "atk>=150")).map { it.id })
        assertEquals(listOf("garchomp"), legalSpecies(data, DexFilters(query = "move:earthquake")).map { it.id })
        assertEquals(listOf("gardevoir"), legalSpecies(data, DexFilters(query = "type:fairy spa>100")).map { it.id })
        assertEquals(listOf("earthquake"), filterMoves(data.moves, DexFilters(query = "earthqake")).map { it.id })
        // A half-typed filter is left out, so the list stays whole instead of showing nothing.
        assertEquals(4, legalSpecies(data, DexFilters(query = "spe >")).size)
        val vm = DexViewModel()
        vm.onTypes(setOf("Fire")); vm.onTab(DexTab.MOVES); vm.openSearch("type:fire")
        assertEquals(DexFilters(tab = DexTab.POKEMON, query = "type:fire"), vm.filters.value)
    }

    @Test fun `owned only keeps owned species and their Megas`() {
        val f = DexFilters(ownedOnly = true)
        assertEquals(true, f.active)
        assertEquals(emptyList<String>(), legalSpecies(data, f).map { it.id })
        val real = app.pokihelp.RealData.data
        assertEquals(setOf("garchomp", "garchompmega", "garchompmegaz"), legalSpecies(real, f, owned = setOf("garchomp")).map { it.id }.toSet())
        assertEquals(listOf("garchomp"), dexRows(data, f, owned = setOf("garchomp")).species.map { it.id })
        val vm = DexViewModel()
        vm.onOwnedOnly()
        assertEquals(true, vm.filters.value.ownedOnly)
        vm.clearFilters()
        assertEquals(false, vm.filters.value.ownedOnly)
    }

    @Test fun `favourites only keeps starred species and their Megas`() {
        val f = DexFilters(favouritesOnly = true)
        assertEquals(true, f.active)
        assertEquals(emptyList<String>(), legalSpecies(data, f).map { it.id })
        val real = app.pokihelp.RealData.data
        assertEquals(setOf("garchomp", "garchompmega", "garchompmegaz"), legalSpecies(real, f, favourites = setOf("garchomp")).map { it.id }.toSet())
        assertEquals(1, dexFilterCount(emptyList(), f))
        val vm = DexViewModel()
        vm.onFavouritesOnly()
        assertEquals(true, vm.filters.value.favouritesOnly)
        vm.clearFilters()
        assertEquals(DexFilters(), vm.filters.value)
    }

    @Test fun `kind filter narrows the Moves tab and counts as active`() {
        val moves = data.moves + Move("bulldoze", "Bulldoze", "Ground", "Physical", 60, 100, 20, 0, "allAdjacent", "") + Move("quickattack", "Quick Attack", "Normal", "Physical", 40, 100, 30, 1, "normal", "")
        assertEquals(listOf("quickattack"), filterMoves(moves, DexFilters(kinds = setOf(MoveKind.PRIORITY))).map { it.id })
        assertEquals(listOf("bulldoze", "earthquake", "quickattack"), filterMoves(moves, DexFilters(kinds = setOf(MoveKind.PRIORITY, MoveKind.HITS_EVERYONE))).map { it.id })
        assertEquals(true, DexFilters(tab = DexTab.MOVES, kinds = setOf(MoveKind.SOUND)).active)
        assertEquals(false, DexFilters(tab = DexTab.POKEMON, kinds = setOf(MoveKind.SOUND)).active)
    }
}
