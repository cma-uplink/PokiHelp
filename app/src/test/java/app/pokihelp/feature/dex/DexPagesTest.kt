package app.pokihelp.feature.dex

import app.pokihelp.TestData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.OverallShare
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

    @Test fun `each filter chip says what is set and its kind can be cleared back to nothing`() {
        val f = { q: String -> app.pokihelp.core.domain.parseQuery(q, data).filters }
        val q = "gar ability:pressure move:earthquake spe>=100 move:garslash"
        assertEquals("Ability", filterChipLabel(FilterGroup.ABILITY, f("gar")))
        assertEquals("Ability: Pressure", filterChipLabel(FilterGroup.ABILITY, f(q)))
        assertEquals("Moves: 2", filterChipLabel(FilterGroup.MOVE, f(q)))
        assertEquals("Speed ≥ 100", filterChipLabel(FilterGroup.STAT, f(q)))
        assertEquals("gar move:earthquake spe>=100 move:garslash", clearFilterGroup(q, FilterGroup.ABILITY, data))
        assertEquals("gar ability:pressure spe>=100", clearFilterGroup(q, FilterGroup.MOVE, data))
        assertEquals("gar ability:pressure move:earthquake move:garslash", clearFilterGroup(q, FilterGroup.STAT, data))
        assertEquals(2, f(q).filter(FilterGroup.MOVE::has).size)
    }

    @Test fun `empty stat ranges are found`() {
        val f = { q: String -> app.pokihelp.core.domain.parseQuery(q, data).filters }
        assertEquals(SearchStat.SPE, emptyStatRange(f("spe>=100 spe<=80")))
        assertEquals(SearchStat.SPE, emptyStatRange(f("spe>100 spe<101")))
        assertNull(emptyStatRange(f("spe>=80 spe<=120 atk>=100")))
        assertNull(emptyStatRange(f("spe=100")))
    }

    @Test fun `name filter sheet starts with the most used, then A to Z without usage`() {
        val options = listOf("protect" to "Protect", "absorb" to "Absorb", "fakeout" to "Fake Out", "acid" to "Acid", "tailwind" to "Tailwind")
        // Unknown ids in the usage list are skipped; what is on already is not offered again.
        assertEquals(listOf("fakeout", "tailwind"), nameFilterStart(options, listOf("fakeout", "missingmove", "protect", "tailwind"), skip = setOf("protect"), n = 2).map { it.first })
        assertEquals(listOf("absorb", "acid", "fakeout"), nameFilterStart(options, emptyList(), skip = emptySet(), n = 3).map { it.first })
    }

    @Test fun `name filter sheet ranks abilities and moves by the format's overall usage`() {
        val f = format().copy(abilityUsage = listOf(OverallShare("intimidate", 0.3)), moveUsage = listOf(OverallShare("protect", 2.0), OverallShare("fakeout", 0.5)))
        assertEquals(listOf("intimidate"), popularIds(f, abilities = true))
        assertEquals(listOf("protect", "fakeout"), popularIds(f, abilities = false))
        assertEquals(emptyList<String>(), popularIds(null, abilities = true))
    }
}
