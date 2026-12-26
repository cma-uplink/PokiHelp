package app.pokihelp.feature.dex

import app.pokihelp.core.data.meta.RankSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RankTrendTest {
    private val snaps = listOf(
        RankSnapshot("2026-12-20", mapOf("garchomp" to 12, "rillaboom" to 1)),
        RankSnapshot("2026-12-18", mapOf("garchomp" to 15)), // out of order on purpose: points come oldest first
        RankSnapshot("2026-12-22", mapOf("rillaboom" to 2)), // garchomp unranked that day: left out
        RankSnapshot("2026-12-25", mapOf("garchomp" to 6, "rillaboom" to 1)),
    )

    @Test fun pointsOldestFirstSkippingUnrankedDays() {
        val t = rankTrend(snaps, "garchomp")!!
        assertEquals(listOf(RankPoint("2026-12-18", 15), RankPoint("2026-12-20", 12), RankPoint("2026-12-25", 6)), t.points)
        assertEquals(6, t.best)
        assertEquals(15, t.worst)
    }

    /** Today's live rank joins when its day is not kept yet; a kept day is never doubled. */
    @Test fun todaysRankJoinsOnce() {
        assertEquals(RankPoint("2026-12-26", 8), rankTrend(snaps, "garchomp", RankPoint("2026-12-26", 8))!!.points.last())
        assertEquals(3, rankTrend(snaps, "garchomp", RankPoint("2026-12-25", 6))!!.points.size)
    }

    /** No history for this Pokémon (under two days): nothing to show. */
    @Test fun noHistoryShowsNothing() {
        assertNull(rankTrend(emptyList(), "garchomp"))
        assertNull(rankTrend(snaps, "missingno"))
        assertNull(rankTrend(emptyList(), "garchomp", RankPoint("2026-12-26", 4))) // today alone is not a trend
        assertNull(rankTrend(listOf(RankSnapshot("2026-12-26", mapOf("garchomp" to 4))), "garchomp", RankPoint("2026-12-26", 4)))
    }

    /** Rank 1 draws at the top: the best kept rank at 0.9, the worst at 0.1; one rank all along is flat. */
    @Test fun chartPutsBetterRanksHigher() {
        val p = rankChartPoints(rankTrend(snaps, "garchomp")!!)
        assertEquals(0.1f, p.first(), 0.001f)
        assertEquals(0.9f, p.last(), 0.001f)
        assertTrue(p[1] > p[0])
        val flat = rankChartPoints(rankTrend(listOf(RankSnapshot("2026-12-20", mapOf("a" to 3)), RankSnapshot("2026-12-21", mapOf("a" to 3))), "a")!!)
        assertEquals(listOf(0.5f, 0.5f), flat)
    }

    @Test fun wordsAreRanksOnly() {
        val t = rankTrend(snaps, "garchomp")!!
        assertEquals("#15 on 18 Dec to #6 on 25 Dec · best #6", rankTrendLine(t))
        assertEquals("Doubles ladder rank over 3 days: rank 15 on 18 Dec, rank 6 on 25 Dec, best rank 6", rankTrendSpoken(t, "Doubles"))
        assertTrue('%' !in rankTrendLine(t))
        assertEquals("ladder rank · live 26 Dec", rankTrendTag("live 26 Dec"))
        assertEquals("ladder rank", rankTrendTag(""))
    }

    /** Smogon months may show a share, labelled as a share of all teams with its source. */
    @Test fun smogonTrendIsLabelled() {
        assertEquals("share of all teams · Smogon Nov 2026", usageTrendTag("Smogon Nov 2026"))
    }
}
