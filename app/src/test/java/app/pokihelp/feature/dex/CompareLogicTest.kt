package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompareLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    @Test fun statDiffsGarchompVsDragonite() { // 108/130/95/80/85/102 vs 91/134/95/100/100/80, both 600
        val d = statDiffs(sp("garchomp"), sp("dragonite"))
        assertEquals(Stat.entries + listOf(null), d.map { it.stat })
        val hp = d.first { it.stat == Stat.HP }
        assertEquals(17, hp.diff); assertEquals(CompareSide.A, hp.winner)
        val atk = d.first { it.stat == Stat.ATK }
        assertEquals(-4, atk.diff); assertEquals(CompareSide.B, atk.winner)
        assertNull(d.first { it.stat == Stat.DEF }.winner) // 95 each
        val total = d.last()
        assertEquals(600, total.a); assertEquals(600, total.b); assertNull(total.winner)
    }

    @Test fun speedBenchmarksAndWhoMovesFirst() {
        val s = speedCompare(sp("garchomp"), sp("dragonite")) // 122/154/169 vs 100/132/145
        assertEquals(listOf("0 SP", "32 SP", "Max"), s.lines.map { it.label })
        assertEquals(listOf(122, 154, 169), s.lines.map { it.a })
        assertEquals(listOf(100, 132, 145), s.lines.map { it.b })
        assertTrue(s.lines.all { it.order == Order.FIRST })
        assertEquals(SpeedSummary.DEPENDS, s.summary) // 0 SP Garchomp (122) is slower than max Dragonite (145)
        assertEquals("Garchomp moves first", speedLineVerdict(s.lines[0], "Garchomp", "Dragonite"))
    }

    @Test fun speedSummaryAlwaysWhenSlowestBeatsFastest() {
        assertEquals(SpeedSummary.A_ALWAYS, speedCompare(sp("garchomp"), sp("snorlax")).summary) // 122 > Snorlax max 90
        val swapped = speedCompare(sp("snorlax"), sp("garchomp"))
        assertEquals(SpeedSummary.B_ALWAYS, swapped.summary)
        assertTrue(swapped.lines.all { it.order == Order.LAST })
        assertEquals("Garchomp moves first", speedLineVerdict(swapped.lines[2], "Snorlax", "Garchomp"))
        assertEquals("Garchomp is faster in every build.", speedSummaryText(swapped.summary, "Snorlax", "Garchomp"))
    }

    @Test fun mirrorIsAllTies() {
        val s = speedCompare(sp("garchomp"), sp("garchomp"))
        assertTrue(s.lines.all { it.order == Order.TIE })
        assertEquals(SpeedSummary.DEPENDS, s.summary)
        assertEquals("Speed tie", speedLineVerdict(s.lines[1], "Garchomp", "Garchomp"))
        assertTrue(statDiffs(sp("garchomp"), sp("garchomp")).all { it.winner == null && it.diff == 0 })
    }

    @Test fun matchupTableKeepsOnlyRowsThatDiffer() { // Dragon/Ground vs Dragon/Flying
        val t = matchupTable(data.typeChart, sp("garchomp"), sp("dragonite"))
        val byType = t.rows.associateBy { it.type }
        assertEquals(4.0, byType.getValue("Ice").a, 0.0); assertEquals(4.0, byType.getValue("Ice").b, 0.0)
        assertEquals(0.0, byType.getValue("Electric").a, 0.0); assertEquals(1.0, byType.getValue("Electric").b, 0.0)
        assertEquals(1.0, byType.getValue("Ground").a, 0.0); assertEquals(0.0, byType.getValue("Ground").b, 0.0)
        assertFalse("Normal" in byType) // neutral for both
        assertTrue(t.rows.none { it.a == 1.0 && it.b == 1.0 })
        assertEquals(ALL_TYPES.size, t.rows.size + t.neutral)
        assertEquals(ALL_TYPES.filter { it in byType }, t.rows.map { it.type }) // type order
    }

    @Test fun matchupWords() {
        assertEquals("×4" to "Weak", matchupWord(4.0))
        assertEquals("×½" to "Resists", matchupWord(0.5))
        assertEquals("×0" to "Immune", matchupWord(0.0))
        assertEquals("×1" to "Neutral", matchupWord(1.0))
    }

    @Test fun rosterDropsBattleOnlyFormesAndTheExcluded() {
        val r = compareRoster(data, exclude = "garchomp").map { it.id }
        assertFalse("garchomp" in r)
        assertFalse("aegislashblade" in r)
        assertTrue("garchompmega" in r) // Megas stay
        assertTrue("darkraimega" in r) // upcoming stays
        assertTrue("dragonite" in r)
        assertEquals(r.size + 1, compareRoster(data).size)
    }
}
