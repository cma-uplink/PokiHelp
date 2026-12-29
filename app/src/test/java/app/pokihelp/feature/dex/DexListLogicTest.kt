package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.TestData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.parseQuery
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DexListLogicTest {
    private val data = TestData.data()

    /** The ability sheet and the ability page list the same Pokémon: only those that are legal now. */
    @Test fun abilityHoldersAreLegalOnes() {
        val real = app.pokihelp.RealData.data
        real.abilities.forEach { a -> assertTrue(a.id, legalHolders(real, a.id).all { it.first.status == "legal" }) }
        assertTrue("legalHolders(" in java.io.File("src/main/java/app/pokihelp/feature/dex/DetailMoves.kt").readText())
    }

    @Test fun `species hides upcoming and sorts by number`() {
        assertEquals(listOf("gardevoir", "garchomp", "garchompmega", "flabebe"), legalSpecies(data, DexFilters()).map { it.id })
    }

    @Test fun `species sorts by speed and filters by query and type`() {
        assertEquals("garchomp", legalSpecies(data, DexFilters(sort = DexOrder.SPEED)).first().id)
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
        // "Clear" takes the filters off; the name typed in the search stays.
        assertEquals(DexFilters(tab = DexTab.MOVES, query = "x", savedQueries = aside), vm.filters.value)
        vm.onQuery("quake"); vm.onTab(DexTab.POKEMON)
        assertEquals("a", vm.filters.value.query)
        assertEquals(mapOf(DexTab.MOVES to "quake"), vm.filters.value.savedQueries)
    }

    @Test fun `typo matches follow direct matches and query filters apply`() {
        assertEquals(listOf("garchomp", "garchompmega"), legalSpecies(data, DexFilters(query = "garchmp")).map { it.id })
        // Direct matches keep the chosen sort (Speed: Garchomp 102 before the Mega's 92).
        assertEquals(listOf("garchomp", "garchompmega"), legalSpecies(data, DexFilters(query = "gar", sort = DexOrder.SPEED)).filter { it.id.startsWith("garchomp") }.map { it.id })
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

    /** Filters set in the pop-ups narrow the list like typed ones, and leave the search field alone. */
    @Test fun pickedFiltersStayOutOfTheSearch() {
        val f = DexFilters(query = "gar").addFilter("spe>=90", data)
        assertEquals("gar" to "spe>=90", f.query to f.picked)
        assertEquals(legalSpecies(data, DexFilters(query = "gar spe>=90")), legalSpecies(data, f))
        assertTrue(DexFilters(picked = "spe>=90").active); assertFalse(DexFilters(tab = DexTab.MOVES, picked = "spe>=90").active)
        // The same bound again replaces the first one, wherever it was set; the other direction adds up.
        assertEquals(DexFilters(query = "gar", picked = "spe>=80"), DexFilters(query = "gar spe>=100").addFilter("spe>=80", data))
        assertEquals("spe<=120 spe>=80", f.addFilter("spe<=120", data).addFilter("spe>=80", data).picked)
        assertEquals(DexFilters(picked = "spe>=90 move:earthquake"), DexFilters(picked = "spe>=90").addFilter("move:earthquake", data))
    }

    @Test fun aFilterIsRemovedWhereverItStands() {
        val f = DexFilters(query = "gar spe>=100", picked = "spe>=10 move:earthquake")
        val (typed, slow, move) = dexParsed(f, data).filters
        assertEquals("gar" to "spe>=10 move:earthquake", f.removeFilter(typed, data).let { it.query to it.picked })
        assertEquals("gar spe>=100" to "move:earthquake", f.removeFilter(slow, data).let { it.query to it.picked })
        assertEquals("gar spe>=100" to "spe>=10", f.removeFilter(move, data).let { it.query to it.picked })
        assertEquals("gar" to "", f.withoutFilters(data).let { it.query to it.picked })
    }

    @Test fun pickedFiltersAreKeptAndCleared() {
        val vm = DexViewModel()
        vm.onQuery("gar"); vm.onPicked("spe>=90"); vm.onTab(DexTab.MOVES); vm.onTab(DexTab.POKEMON)
        assertEquals("gar" to "spe>=90", vm.filters.value.let { it.query to it.picked })
        assertEquals(vm.filters.value, restoreFilters(saveFilters(vm.filters.value)))
        // Text saved before the pop-ups had a place of their own.
        assertEquals("", restoreFilters(saveFilters(DexFilters()).replace(Regex(",\"picked\":\"[^\"]*\""), ""))?.picked)
        // As 0.50 wrote it: no picked, reversed or itemCategory.
        val old = """{"tab":"MOVES","query":"quake","sort":"SPEED","pokemonTypes":["Fire"],"moveTypes":["Ground"],"categories":["Physical"],"kinds":["CONTACT"],"ownedOnly":false,"favouritesOnly":true,"savedQueries":{"POKEMON":"gar spe>=90"},"column":"SPE","showForms":true}"""
        assertEquals(
            DexFilters(
                DexTab.MOVES, "quake", sort = DexOrder.SPEED, column = DexColumn.SPE, showForms = true, pokemonTypes = listOf("Fire"), moveTypes = setOf("Ground"), categories = setOf("Physical"),
                kinds = setOf(MoveKind.CONTACT), favouritesOnly = true, savedQueries = mapOf(DexTab.POKEMON to "gar spe>=90"),
            ),
            restoreFilters(old),
        )
        vm.clearFilters(); assertEquals("gar" to "", vm.filters.value.let { it.query to it.picked })
        vm.onPicked("spe>=90"); vm.openSearch("type:fire"); assertEquals("", vm.filters.value.picked)
    }

    @Test fun everySortRunsBothWays() {
        fun ids(o: DexOrder, reversed: Boolean) = legalSpecies(data, DexFilters(sort = o, reversed = reversed), ranks = mapOf("garchomp" to 1, "gardevoir" to 2)).map { it.id }
        val stats = mapOf<DexOrder, (app.pokihelp.core.data.Species) -> Int>(
            DexOrder.HP to { it.baseStats.hp }, DexOrder.ATK to { it.baseStats.atk }, DexOrder.DEF to { it.baseStats.def }, DexOrder.SPA to { it.baseStats.spa },
            DexOrder.SPD to { it.baseStats.spd }, DexOrder.SPEED to { it.baseStats.spe }, DexOrder.BST to { it.baseStats.total },
        )
        stats.forEach { (o, stat) ->
            val high = legalSpecies(data, DexFilters(sort = o)).map(stat); val low = legalSpecies(data, DexFilters(sort = o, reversed = true)).map(stat)
            assertEquals(o.name, high.sortedDescending(), high); assertEquals(o.name, low.sorted(), low)
        }
        assertEquals(ids(DexOrder.NAME, false).reversed(), ids(DexOrder.NAME, true))
        assertEquals(listOf("garchomp", "gardevoir"), ids(DexOrder.RANK, false).take(2)); assertEquals(listOf("gardevoir", "garchomp"), ids(DexOrder.RANK, true).take(2))
        assertFalse(DexFilters().highFirst); assertTrue(DexFilters(sort = DexOrder.SPEED).highFirst); assertFalse(DexFilters(sort = DexOrder.SPEED, reversed = true).highFirst)
    }

    @Test fun filterWords() {
        val on = parseQuery("spe>=100 move:earthquake", data).filters
        assertEquals("Speed at least 100", filterValueText(FilterGroup.STAT, on)); assertEquals("Earthquake", filterValueText(FilterGroup.MOVE, on)); assertNull(filterValueText(FilterGroup.ABILITY, on))
        assertEquals("Speed 100+", shortFilterLabel(on[0]))
        assertEquals(listOf(null, "One filter is on", "Two filters are on", "12 filters are on"), listOf(0, 1, 2, 12).map(::filtersOnText))
        assertEquals(listOf("No moves found", "Show 1 move", "Show 24 moves"), listOf(0, 1, 24).map { showResultsText(it, "move", "moves") })
    }

    @Test fun usageColumns() {
        val live = ItemUsage(listOf("lifeorb", "choicescarf")); val smogon = ItemUsage(listOf("lifeorb"), mapOf("lifeorb" to 0.182))
        assertEquals(listOf("#2", "–"), listOf("choicescarf", "leftovers").map { itemUsageText(it, live) })
        assertEquals("18.2%", itemUsageText("lifeorb", smogon)); assertEquals("–", itemUsageText("choicescarf", smogon))
        assertEquals(null, itemCategoryNow(DexFilters(), ItemUsage())); assertEquals(app.pokihelp.feature.teams.page.ItemCategory.POPULAR, itemCategoryNow(DexFilters(), live))
        assertEquals(null, itemCategoryNow(DexFilters(query = "orb"), live))
        // The move and ability pop-ups: a share from Smogon, a place from live data.
        assertEquals(listOf("31%", "#4", null), listOf(NameOption("a", "A", share = 0.31), NameOption("a", "A", place = 3), NameOption("a", "A")).map { it.usageText })
        val held = holderCounts(data); data.abilities.forEach { assertEquals(it.id, legalHolders(data, it.id).size, held[it.id]) }
    }
}
