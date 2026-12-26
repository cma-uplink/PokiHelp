package app.pokihelp.core.domain

import app.pokihelp.RealData
import app.pokihelp.core.data.Species
import app.pokihelp.feature.dex.filterItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Search forgives typos, marks and community short names (owner pick, 2026-12-25). */
class ForgivingSearchTest {
    private val real = RealData.data
    private val species = real.species

    private fun top(query: String, list: List<Species> = species, n: Int = 10) = rankByName(list, query, n) { it.name }.map { it.name }

    @Test fun garchopFindsGarchompFirst() {
        assertEquals("Garchomp", top("garchop").first())
    }

    @Test fun exactComesBeforeAnyTypo() {
        val q = SearchQuery.of("incineroar")
        val found = rankByName(species, "incineroar", 50) { it.name }
        assertEquals("Incineroar", found.first().name)
        val ranks = found.map { q.rank(it.name)!! }
        assertEquals(ranks.sorted(), ranks)
    }

    @Test fun marksAndSpacesAreIgnored() {
        assertEquals("Mr. Mime", top("mr mime").first())
        assertEquals("Mr. Mime", top("MR.MIME").first())
        assertEquals("Farfetch\u2019d", top("farfetchd").first())
        assertEquals("Farfetch\u2019d", top("farfetch'd").first())
    }

    @Test fun regionWordsAndAnyWordOrderMatchForms() {
        val alolan = species.firstOrNull { it.name.endsWith("-Alola") } ?: return
        val base = alolan.name.removeSuffix("-Alola")
        assertEquals(alolan.name, top("alolan $base").first())
        assertEquals("Charizard-Mega-X", top("mega charizard x").first())
    }

    @Test fun rotomWFindsRotomWash() {
        assertTrue(species.any { it.name == "Rotom-Wash" })
        assertEquals("Rotom-Wash", top("rotom w").first())
        assertEquals("Rotom-Wash", top("wash rotom").first())
    }

    @Test fun nicknamesFindTheirPokemonAndItsForms() {
        assertEquals(listOf("Tyranitar", "Tyranitar-Mega"), top("ttar").filter { it.startsWith("Tyranitar") })
        assertTrue(top("zard").containsAll(species.filter { it.name.startsWith("Charizard") }.map { it.name }))
        assertEquals("Farigiraf", top("faris").first())
        assertEquals("Leftovers", filterItems(real.items, "lefties").first().name)
        assertEquals("Assault Vest", filterItems(real.items, "AV").first().name)
        assertEquals("Earthquake", rankByName(real.moves, "eq", 50) { it.name }.last().name)
    }

    @Test fun halfTypedTyposStillFindTheName() {
        assertEquals("Incineroar", top("incinr").first())
        assertEquals("Garchomp", top("garhc").first())
    }

    @Test fun threeLetterQueriesNeverTypoMatch() {
        for (q in listOf("grc", "pkc", "xyz", "chr", "abc", "ga", "z")) {
            val query = SearchQuery.of(q)
            for (name in species.map { it.name } + real.moves.map { it.name } + real.items.map { it.name }) {
                val r = query.rank(name) ?: continue
                assertTrue("$q matched $name as a typo", isDirect(r))
            }
        }
    }

    /** The ranking before this change: exact, prefix, substring, ties by squashed name. A correct prefix keeps its top. */
    @Test fun correctPrefixKeepsTheSameTopResults() {
        fun old(q: String, names: List<String>): List<String> {
            val n = normalizeForSearch(q)
            return names.mapNotNull { name ->
                val s = normalizeForSearch(name)
                when { s == n -> 0; s.startsWith(n) -> 1; else -> null }?.let { Triple(it, s, name) }
            }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
        }
        val pools = listOf(species.map { it.name }, real.moves.map { it.name }, real.items.map { it.name })
        for (q in listOf("garch", "char", "drag", "incin", "flutt", "pro", "fake", "choice", "sitrus", "thunder")) for (names in pools) {
            val before = old(q, names)
            if (before.isEmpty()) continue
            assertEquals(q, before, rankByName(names, q, before.size) { it })
        }
    }

    @Test fun everyNicknameTargetIsInTheData() {
        val names = (species.map { it.name } + real.items.map { it.name } + real.moves.map { it.name }).toSet()
        assertTrue(SearchNicknames.ENTRIES.size in 30..60)
        for ((nick, targets) in SearchNicknames.ENTRIES) for (t in targets) assertTrue("$nick -> $t", t in names)
    }

    /** Every keystroke of a few searches over the species list, warmed up first; the median query must stay under 5 ms. */
    @Test fun speciesSearchIsFast() {
        val typed = listOf("garchop", "incineroar", "rotom w", "farfetchd", "mega charizard x", "ttar", "dragapult", "kingambitt")
            .flatMap { w -> (1..w.length).map { w.substring(0, it) } }
        repeat(30) { typed.forEach { rankByName(species, it, species.size) { s -> s.name } } }
        val times = typed.map { q ->
            val start = System.nanoTime()
            repeat(20) { rankByName(species, q, species.size) { s -> s.name } }
            (System.nanoTime() - start) / 20 / 1000.0
        }.sorted()
        val median = times[times.size / 2]
        val worst = times.last()
        println("FUZZY_TIMING species=${species.size} queries=${typed.size} median=${"%.1f".format(median)}µs worst=${"%.1f".format(worst)}µs")
        assertTrue("median $median µs", median < 5_000)
    }
}
