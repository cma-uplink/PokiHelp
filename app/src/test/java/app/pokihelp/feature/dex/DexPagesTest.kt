package app.pokihelp.feature.dex

import app.pokihelp.TestData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.domain.SearchStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DexPagesTest {
    private val data = TestData.data()

    @Test fun `item users rank by teams running it and skip unknown species`() {
        val f = format(
            mon("gardevoir", 1, 0.40, items = listOf(Share("garchompite", 0.10))),   // 0.04 of teams
            mon("garchomp", 2, 0.20, items = listOf(Share("garchompite", 0.90))),    // 0.18 of teams
            mon("missingno", 3, 0.50, items = listOf(Share("garchompite", 1.0))),
            mon("flabebe", 4, 0.10, items = listOf(Share("leftovers", 1.0))),
        )
        assertEquals(listOf("garchomp" to 0.90, "gardevoir" to 0.10), itemUsers(f, "garchompite", data).map { it.species.id to it.share })
        assertEquals(emptyList<ItemUser>(), itemUsers(f, "lifeorb", data))
    }

    @Test fun `item page reads real usage only`() {
        assertNull(realUsage(usageFile(label = "Sample"), doubles = true))
        assertNull(realUsage(null, doubles = true))
        assertNull(realUsage(usageFile(), doubles = false))
        assertEquals("Reg M-D", realUsage(usageFile(), doubles = true)?.regulation)
    }

    @Test fun `share text never reads as zero`() {
        assertEquals("<1%", shareText(0.004))
        assertEquals("1%", shareText(0.006))
        assertEquals("42%", shareText(0.42))
    }

    @Test fun `stat sheet writes tokens the search box reads`() {
        assertEquals("spe>=100", statToken(SearchStat.SPE, true, 100))
        assertEquals("bst<=500", statToken(SearchStat.BST, false, 500))
        assertEquals(listOf("garchompmega"), legalSpecies(data, DexFilters(query = statToken(SearchStat.ATK, true, 150))).map { it.id })
    }

    @Test fun `a new stat bound replaces the same direction and keeps ranges`() {
        assertEquals("gar spe<=120 spe>=100", addFilter("gar spe>=80 spe<=120", "spe>=100", data))
        assertEquals("spe>=80 spe<=120", addFilter("spe>=80", "spe<=120", data))
        assertEquals("move:earthquake ability:pressure", addFilter("ability:pressure move:earthquake", "ability:pressure", data))
        assertEquals("move:earthquake move:garchompslash", addFilter("move:earthquake", "move:garchompslash", data))
    }

    @Test fun `empty stat ranges are found`() {
        val f = { q: String -> app.pokihelp.core.domain.parseQuery(q, data).filters }
        assertEquals(SearchStat.SPE, emptyStatRange(f("spe>=100 spe<=80")))
        assertEquals(SearchStat.SPE, emptyStatRange(f("spe>100 spe<101")))
        assertNull(emptyStatRange(f("spe>=80 spe<=120 atk>=100")))
        assertNull(emptyStatRange(f("spe=100")))
    }
}
