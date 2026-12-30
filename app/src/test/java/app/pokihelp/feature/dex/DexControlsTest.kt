package app.pokihelp.feature.dex

import app.pokihelp.feature.teams.page.ItemCategory
import app.pokihelp.TestData
import app.pokihelp.core.domain.parseQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DexControlsTest {
    private val data = TestData.data()

    @Test fun theSearchHintCountsPokemonOnly() {
        assertEquals("Search 370 Pokémon", dexSearchHint(DexTab.POKEMON, 370))
        assertEquals("Search Pokémon", dexSearchHint(DexTab.POKEMON))
        assertEquals("Search moves", dexSearchHint(DexTab.MOVES, 370))
    }

    @Test fun moveChipsSayWhatIsPicked() {
        val f = DexFilters(DexTab.MOVES, moveTypes = setOf("Fire"), categories = setOf("Status", "Physical"))
        assertEquals("Fire", movePartLabel(MovePart.TYPE, f)); assertEquals("Category: 2", movePartLabel(MovePart.CATEGORY, f)); assertEquals("Kind", movePartLabel(MovePart.KIND, f))
        assertEquals(listOf("Physical", "Status"), movePartPicks(MovePart.CATEGORY, f)) // the sheet's order, not the order of the taps
    }

    @Test fun itemChipsStartWithTheThreeOfTheRow() {
        val all = ItemCategory.entries.toList()
        assertEquals(listOf(ItemCategory.POPULAR, ItemCategory.CHOICE, ItemCategory.BERRIES), dexItemChips(all).take(3))
        assertEquals(all.toSet(), dexItemChips(all).toSet()); assertEquals(all.size, dexItemChips(all).size)
        assertEquals(listOf(ItemCategory.BERRIES), dexItemChips(listOf(ItemCategory.BERRIES)))
    }

    @Test fun activeChipsMatchTheFilterCount() {
        val parsed = parseQuery("spe>100 move:earthquake", data)
        val f = DexFilters(query = "spe>100 move:earthquake", pokemonTypes = listOf("Fire", "Water"), ownedOnly = true, favouritesOnly = true)
        var removed = ""
        val chips = activeChips(f, parsed.filters, { removed = "types=$it" }, { removed = "owned" }, { removed = "fav" }, { removed = "query=$it" })
        assertEquals(listOf("Fire", "Water", "Speed > 100", "Learns Earthquake", "Owned", "Favourites"), chips.map { it.label })
        assertEquals(dexFilterCount(parsed.filters, f), chips.size)
        chips[2].remove(); assertEquals("query=${parsed.filters[0]}", removed)
        chips[0].remove(); assertEquals("types=[Water]", removed)
        chips[4].remove(); assertEquals("owned", removed)
    }

    /** The Moves tab's three chips say what is picked themselves, so it has no second line. */
    @Test fun onlyPokemonFiltersGetTheirOwnLine() = assertEquals(
        emptyList<String>(), activeChips(DexFilters(tab = DexTab.MOVES, moveTypes = setOf("Ground"), categories = setOf("Physical")), emptyList(), {}, {}, {}, {}).map { it.label },
    )

    /** Abilities and Items have no filters, so what is set for moves is neither counted nor cleared there. */
    @Test fun onlyTheTabsOwnFiltersCount() {
        val f = DexFilters(moveTypes = setOf("Ground"), categories = setOf("Physical"), kinds = setOf(MoveKind.SPREAD), pokemonTypes = listOf("Fire"))
        assertEquals(listOf(1, 3, 0, 0, 0), DexTab.entries.map { tabFilterCount(emptyList(), f.copy(tab = it)) })
    }

    @Test fun everyTabHasItsOwnHelp() = assertEquals(DexTab.entries.size, DexTab.entries.map { dexHelp(it).title }.toSet().size)

    @Test fun helpDescribesTheNewControls() {
        assertTrue(DEX_HELP.lines.any { "Sort" in it }); assertTrue(DEX_HELP.lines.any { "chips under the search box" in it })
        assertFalse(DEX_HELP.lines.any { "chip bar" in it })
    }

    /** Wave 3 follow-up: the button row never scrolls. */
    @Test fun buttonsShareOneRowWithoutScrolling() = assertFalse("horizontalScroll" in java.io.File("src/main/java/app/pokihelp/feature/dex/DexControls.kt").readText())
}
