package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.liveMovers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wisp ideas 9-11: tiers by usage rank, rank arrows against an old enough snapshot, and the Smogon source line. */
class TierLogicTest {
    private val data = RealData.data
    private val chomp = data.speciesById.getValue("garchomp")

    private fun row(rank: Int) = UsageRow(mon("garchomp", rank, 0.0, null), chomp, "Garchomp", null, rankOnly = true)
    private fun rows(n: Int) = (1..n).map(::row)

    @Test fun noRowsNoTiers() = assertEquals(emptyList<Tier>(), tiersByRank(emptyList()))

    @Test fun fewerThanFiveIsOnlyS() {
        val t = tiersByRank(rows(3))
        assertEquals(listOf("S"), t.map { it.name })
        assertEquals(listOf(1, 2, 3), t.single().rows.map { it.mon.rank })
    }

    @Test fun tiersFollowTheRankBands() {
        val t = tiersByRank(rows(60).shuffled(java.util.Random(7)))
        assertEquals(listOf("S", "A", "B", "C", "D"), t.map { it.name })
        assertEquals(listOf(5, 10, 15, 20, 10), t.map { it.rows.size })
        assertEquals((1..5).toList(), t[0].rows.map { it.mon.rank }) // in rank order within a tier
        assertEquals(listOf(6, 15), t[1].rows.map { it.mon.rank }.let { listOf(it.first(), it.last()) })
        assertEquals(listOf(16, 30), t[2].rows.map { it.mon.rank }.let { listOf(it.first(), it.last()) })
        assertEquals(listOf(31, 50), t[3].rows.map { it.mon.rank }.let { listOf(it.first(), it.last()) })
        assertEquals(51, t[4].rows.first().mon.rank)
    }

    @Test fun emptyBandsAreLeftOut() {
        // A search can leave gaps: ranks 2 and 40 give S and C only, never an empty A or B.
        assertEquals(listOf("S", "C"), tiersByRank(listOf(row(40), row(2))).map { it.name })
        assertEquals("S", tierOf(5)); assertEquals("A", tierOf(6)); assertEquals("A", tierOf(15)); assertEquals("B", tierOf(16))
        assertEquals("B", tierOf(30)); assertEquals("C", tierOf(31)); assertEquals("C", tierOf(50)); assertEquals("D", tierOf(51))
    }

    @Test fun arrowWords() {
        assertEquals("▲3", arrowText(RankArrow(Mover.RISING, 3)))
        assertEquals("▼2", arrowText(RankArrow(Mover.FALLING, 2)))
        assertEquals("NEW", arrowText(RankArrow(Mover.NEW, 0)))
        assertEquals("up 1 place", arrowSpoken(RankArrow(Mover.RISING, 1)))
        assertEquals("down 2 places", arrowSpoken(RankArrow(Mover.FALLING, 2)))
    }

    @Test fun liveArrowsNeedABase() {
        val now = mapOf("garchomp" to 1, "pelipper" to 2)
        assertTrue(liveArrows(now, null).isEmpty())
        assertTrue(liveArrows(now, emptyMap()).isEmpty())
    }

    @Test fun liveArrowsCountPlacesAndNewOnlyAgainstABase() {
        val now = mapOf("garchomp" to 1, "pelipper" to 2, "rillaboom" to 3, "incineroar" to 4, "sneasler" to 5, "kingambit" to 6)
        val base = mapOf("incineroar" to 1, "pelipper" to 2, "rillaboom" to 3, "garchomp" to 4, "sneasler" to 5)
        val a = liveArrows(now, base)
        assertEquals(RankArrow(Mover.RISING, 3), a["garchomp"])
        assertEquals(RankArrow(Mover.FALLING, 3), a["incineroar"])
        assertEquals(RankArrow(Mover.NEW, 0), a["kingambit"])
        assertNull(a["pelipper"]) // same place: no arrow
        assertNull(a["sneasler"])
    }

    @Test fun aBaseWithNothingInCommonNeverMarksEveryRowNew() {
        val now = mapOf("garchomp" to 1, "pelipper" to 2)
        assertTrue(liveArrows(now, mapOf("oldid" to 1, "other" to 2)).isEmpty())
    }

    @Test fun smogonArrowsUsePrevRank() {
        val f = format(
            mon("garchomp", 1, 0.3).copy(prevRank = 4), mon("pelipper", 2, 0.2).copy(prevRank = 1),
            mon("rillaboom", 3, 0.1).copy(prevRank = 3), mon("sneasler", 4, 0.05).copy(prevRank = null),
        ).copy(months = listOf("2026-10", "2026-11"))
        val a = smogonArrows(f)
        assertEquals(RankArrow(Mover.RISING, 3), a["garchomp"])
        assertEquals(RankArrow(Mover.FALLING, 1), a["pelipper"])
        assertNull(a["rillaboom"])
        assertEquals(RankArrow(Mover.NEW, 0), a["sneasler"])
    }

    @Test fun smogonArrowsHiddenWithoutALastMonth() {
        val one = format(mon("garchomp", 1, 0.3).copy(prevRank = null), mon("pelipper", 2, 0.2).copy(prevRank = null))
        assertTrue(smogonArrows(one).isEmpty()) // one month only
        assertTrue(smogonArrows(one.copy(months = listOf("2026-10", "2026-11"))).isEmpty()) // no prevRank anywhere: never all NEW
    }

    @Test fun usageRowsShowLiveArrowsOnlyOnceASnapshotIsSevenDaysOld() {
        fun live(vararg ids: String) = LiveRankings(format(*ids.mapIndexed { i, id -> mon(id, i + 1, 0.0, null) }.toTypedArray()).copy(rankOnly = true), "2026-12-22", 0L)
        val now = live("garchomp", "pelipper", "rillaboom", "incineroar", "kingambit")
        val shown = ShownUsage(now.format, live = true, updated = "2026-12-22")
        val snap = RankSnapshot("2026-12-17", mapOf("incineroar" to 1, "pelipper" to 2, "rillaboom" to 3, "garchomp" to 4))
        assertNull(liveMovers(now, listOf(snap))) // 5 days: no base
        val before = buildMetaState(data, usageFile(), null, true, shown, movers = null)
        assertTrue(before.live!!.rows.all { it.arrow == null })
        val m = liveMovers(now, listOf(snap.copy(day = "2026-12-15")))!!
        val after = buildMetaState(data, usageFile(), null, true, shown, movers = m).live!!.rows.associateBy { it.id }
        assertEquals(RankArrow(Mover.RISING, 3), after.getValue("garchomp").arrow)
        assertEquals(RankArrow(Mover.NEW, 0), after.getValue("kingambit").arrow)
        assertNull(after.getValue("pelipper").arrow)
    }

    @Test fun aSmogonNewRowSaysNewOnceNotTwice() {
        val f = format(mon("garchomp", 1, 0.3, prevUsage = null).copy(prevRank = null), mon("pelipper", 2, 0.2).copy(prevRank = 1))
            .copy(months = listOf("2026-10", "2026-11"))
        val r = usageRows(f, data, smogonArrows(f)).first { it.id == "garchomp" }
        assertEquals(Mover.NEW, r.mover?.kind)
        assertNull(shownArrow(r)) // the trend word already says New
        assertEquals(RankArrow(Mover.FALLING, 1), shownArrow(usageRows(f, data, smogonArrows(f)).first { it.id == "pelipper" }))
    }

    @Test fun smogonSourceLine() {
        assertEquals("From 1,063,949 battles · Nov 2026", battlesLine(format().copy(battles = 1_063_949)))
        assertEquals("From 1,063,949 battles", battlesLine(format().copy(battles = 1_063_949), withMonth = false))
        assertNull(battlesLine(format().copy(battles = 0)))
    }

    @Test fun theUsageHeaderNamesTheBattlesAndTheArrowsBase() {
        val f = format(mon("garchomp", 1, 0.3).copy(prevRank = 2), mon("pelipper", 2, 0.2).copy(prevRank = 1))
            .copy(months = listOf("2026-10", "2026-11"), battles = 5_000)
        val s = buildMetaState(data, usageFile(doubles = f), null, true)
        assertEquals("From 5,000 battles", usageSecondLine(s)) // the line above names the month
        assertEquals("Oct 2026", arrowSince(s))
        assertEquals("▲ and ▼ are places moved since Oct 2026. NEW wasn't ranked then.", arrowNote("Oct 2026"))
        assertNull(arrowSince(buildMetaState(data, usageFile(), null, true))) // one month: no arrows, no note
    }

    @Test fun tierTileNamesTheMainItem() {
        val r = UsageRow(mon("garchomp", 2, 0.0, null, items = listOf(Share("", 0.6), Share("lifeorb", 0.2), Share("choicescarf", 0.1))), chomp, "Garchomp", null, true)
        assertEquals("lifeorb", mainItem(r.mon, data))
        assertNull(mainItem(mon("garchomp", 2, 0.0, null), data))
        assertEquals("Rank 2, Garchomp, Life Orb", tileSpoken(r, data))
    }
}
