package app.pokihelp.feature.dex

import app.pokihelp.TestData
import app.pokihelp.core.domain.parseQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DexControlsTest {
    private val data = TestData.data()

    @Test fun controlRowFitsAt411And360() { assertTrue(dexControlsFit(379f, 84f, 116f)); assertTrue(dexControlsFit(328f, 80f, 112f)) }

    @Test fun buttonsDropUnderSearchAtLargeTextAnd320() { assertFalse(dexControlsFit(328f, 96f, 132f)); assertFalse(dexControlsFit(296f, 80f, 112f)) }

    @Test fun eachTabGetsItsControls() {
        assertEquals(listOf(DexControl.SORT, DexControl.FILTERS), dexControls(DexTab.POKEMON))
        assertEquals(listOf(DexControl.FILTERS), dexControls(DexTab.MOVES))
        assertEquals(emptyList<DexControl>(), dexControls(DexTab.ABILITIES)); assertEquals(emptyList<DexControl>(), dexControls(DexTab.ITEMS))
    }

    @Test fun activeChipsMatchTheFilterCount() {
        val parsed = parseQuery("spe>100 move:earthquake", data)
        val f = DexFilters(query = "spe>100 move:earthquake", pokemonTypes = listOf("Fire", "Water"), ownedOnly = true, favouritesOnly = true)
        var removed = ""
        val chips = activeChips(f, parsed.filters, { removed = "types=$it" }, { removed = "owned" }, { removed = "fav" }, {})
        assertEquals(listOf("Fire", "Water", "Owned", "Favourites"), chips.map { it.label })
        assertEquals(dexFilterCount(parsed.filters, f), chips.size + parsed.filters.size)
        chips[0].remove(); assertEquals("types=[Water]", removed)
        chips[2].remove(); assertEquals("owned", removed)
    }

    @Test fun movesChipsAreTypesAndCategories() = assertEquals(
        listOf("Ground", "Physical"),
        activeChips(DexFilters(tab = DexTab.MOVES, moveTypes = setOf("Ground"), categories = setOf("Physical")), emptyList(), {}, {}, {}, {}).map { it.label },
    )

    @Test fun helpDescribesTheNewControls() {
        assertTrue(DEX_HELP.lines.any { "Sort" in it }); assertTrue(DEX_HELP.lines.any { "chips under the search box" in it })
        assertFalse(DEX_HELP.lines.any { "chip bar" in it })
    }
    /** Wave 3 follow-up: the button row never scrolls; Column moved into the Sort sheet. */
    @Test fun buttonsShareOneRowWithoutScrolling() {
        assertTrue(dexButtonsFit(328f, listOf(119f, 97f, 77f)))
        assertFalse(dexButtonsFit(328f, listOf(144f, 115f, 77f)))
        assertTrue(dexButtonsFit(100f, emptyList()))
        val src = java.io.File("src/main/java/app/pokihelp/feature/dex/DexControls.kt").readText()
        assertFalse("horizontalScroll" in src)
        assertFalse("onColumn" in src)
        assertTrue("COLUMN_SHEET_TITLE" in java.io.File("src/main/java/app/pokihelp/feature/dex/DexScreen.kt").readText())
    }
}
