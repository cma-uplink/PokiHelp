package app.pokihelp.core.domain

import app.pokihelp.RealData
import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSearchTest {
    private val data = TestData.data()
    private val real = RealData.data

    // --- fuzzy matcher ---

    @Test fun ranksExactPrefixWordSubstringNicknameThenTypos() {
        assertEquals(RANK_EXACT, matchRank("garchomp", "garchomp"))
        assertEquals(RANK_PREFIX, matchRank("Garchomp-Mega", "garchomp"))
        assertEquals(RANK_WORD, matchRank("Rotom-Wash", "wash"))
        assertEquals(RANK_CONTAINS, matchRank("garchomp", "chomp"))
        assertEquals(RANK_NICKNAME, matchRank("Tyranitar", "ttar"))
        assertEquals(RANK_TYPO + 1, matchRank("garchomp", "garchmp")) // one letter missing
        assertEquals(RANK_TYPO + 1, matchRank("garchomp", "garhcomp")) // swapped letters cost one
        assertEquals(0, matchRank("anything", ""))
    }

    @Test fun typoBudgetScalesWithQueryLength() {
        assertEquals(0, maxEdits(3)); assertEquals(1, maxEdits(4)); assertEquals(1, maxEdits(6)); assertEquals(2, maxEdits(7))
        assertNull(matchRank("chandelure", "char")) // the whole name or a word, never a prefix: "char" is far from both
        assertNull(matchRank("pikachu", "pkchu")) // two edits are too many for five letters
        assertNull(matchRank("charizard", "chrzrd")) // two edits in six letters
        assertEquals(RANK_TYPO + 2, matchRank("garchomp", "gerchomb")) // two edits in eight letters
    }

    @Test fun typosMatchAWordOfLongNames() {
        assertEquals(RANK_TYPO + 1, matchRank("Charizard-Mega-X", "charizrd"))
        assertEquals(1, editDistance("charizrd", "charizard", 2))
        assertNull(editDistance("xxxxxxxx", "charizard", 2))
    }

    @Test fun typosFindTheRightPokemonInRealData() {
        val legal = real.species.filter { it.status == "legal" && !it.isBattleOnly }
        for ((typo, want) in listOf("garchmp" to "garchomp", "charizrd" to "charizard", "pikchu" to "pikachu", "incinroar" to "incineroar")) {
            assertEquals(typo, want, matchSpecies(legal, ParsedQuery(typo, emptyList())).minByOrNull { it.second }?.first?.id)
        }
    }

    // --- parser ---

    @Test fun parsesTypeStatMoveAndAbilityTokens() {
        val p = parseQuery("type:fire speed > 100 move:protect ability:intimidate", real)
        assertEquals("", p.text)
        assertEquals(
            listOf("Fire type", "Speed > 100", "Learns Protect", "Has Intimidate"),
            p.filters.map { it.label },
        )
        assertTrue(p.hasFilters)
    }

    @Test fun statTokensAcceptEveryNameAndSign() {
        val p = parseQuery("spe>100 atk>=120 hp<80 def<=90 spa=100 spd>1 bst>=600 attack>1 spdef>1 total<700 garch", data)
        assertEquals("garch", p.text)
        val stats = p.filters.map { (it as QueryFilter.StatCompare).let { s -> Triple(s.stat, s.op, s.value) } }
        assertEquals(
            listOf(
                Triple(SearchStat.SPE, ">", 100), Triple(SearchStat.ATK, ">=", 120), Triple(SearchStat.HP, "<", 80),
                Triple(SearchStat.DEF, "<=", 90), Triple(SearchStat.SPA, "=", 100), Triple(SearchStat.SPD, ">", 1),
                Triple(SearchStat.BST, ">=", 600), Triple(SearchStat.ATK, ">", 1), Triple(SearchStat.SPD, ">", 1),
                Triple(SearchStat.BST, "<", 700),
            ),
            stats,
        )
    }

    @Test fun valuesForgiveTyposAndQuotes() {
        assertEquals("Learns Protect", parseQuery("move:protct", real).filters.single().label)
        assertEquals("Learns Close Combat", parseQuery("move:\"close combat\"", real).filters.single().label)
        assertEquals("Learns Close Combat", parseQuery("move:closecombat", real).filters.single().label)
        assertEquals("Learns Thunder", parseQuery("move:thunder", real).filters.single().label) // exact beats Thunderbolt
        assertEquals("Fire type", parseQuery("TYPE:Fi", real).filters.single().label) // shorter prefix wins
    }

    @Test fun unknownValuesAreFlaggedAndIgnored() {
        val p = parseQuery("move:zzzzz garchomp", data)
        assertEquals(listOf(QueryFilter.Unknown("move:zzzzz", "move", "zzzzz", 0..9)), p.filters)
        assertFalse(p.hasFilters)
        assertTrue(p.matches(TestData.gardevoir))
    }

    @Test fun halfTypedKeysAreSkipped() {
        val p = parseQuery("move: gar", data)
        assertEquals("gar", p.text)
        assertTrue(p.filters.isEmpty())
    }

    @Test fun filtersTestSpecies() {
        val p = parseQuery("type:ground spe>100 move:earthquake ability:pressure", data)
        assertTrue(p.matches(TestData.garchomp))
        assertFalse(p.matches(TestData.garchompMega)) // Speed 92
        assertFalse(parseQuery("type:fairy", data).matches(TestData.garchomp))
    }

    @Test fun tokensAreAddedAndRemovedCleanly() {
        assertEquals("garchomp spe>=100", addToken("garchomp ", "spe>=100"))
        assertEquals("spe>=100", addToken("", "spe>=100"))
        val q = "garchomp speed > 100  move:protect"
        assertEquals("garchomp move:protect", removeToken(q, parseQuery(q, real).filters[0]))
        // Not in the query at all: unchanged.
        assertEquals("abc", removeToken("abc", QueryFilter.Unknown("zzz", "move", "zzz")))
    }

    @Test fun removingCutsTheFiltersOwnPlaceNotTheFirstLookAlike() {
        val q = "spe>100 spe>10"
        val f = parseQuery(q, data).filters
        assertEquals("spe>100", removeToken(q, f[1]))
        assertEquals("spe>10", removeToken(q, f[0]))
        // The query changed since parsing: falls back to the first copy of the text.
        assertEquals("garchomp", removeToken("garchomp spe>10", f[1]))
    }

    @Test fun anUnclosedQuoteTakesOneWordAndLeavesTheRest() {
        val p = parseQuery("move:\"close com garchomp", real)
        assertEquals(listOf("Learns Close Combat"), p.filters.map { it.label })
        assertEquals("com garchomp", p.text)
    }

    @Test fun halfTypedFiltersArePendingAndLeftOut() {
        for (q in listOf("spe >", "spe>=", "speed > ", "type:", "move:\"")) {
            val p = parseQuery(q, data)
            assertTrue(q, p.pending)
            assertTrue(q, p.filters.isEmpty() && p.text.isEmpty())
        }
        val p = parseQuery("type:ground atk >", data)
        assertTrue(p.pending)
        assertEquals(listOf("Ground type"), p.filters.map { it.label })
        assertFalse(parseQuery("spe>1", data).pending)
    }
}
