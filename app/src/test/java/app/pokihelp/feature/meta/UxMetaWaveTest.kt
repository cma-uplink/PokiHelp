package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.team
import app.pokihelp.core.data.meta.MetaFixtures.tournament
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.designsystem.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** UI wave (B32–B35, A1, A4, A8, A10): the Meta tabs' new wording, grouping and colours. */
class UxMetaWaveTest {
    private val data = RealData.data

    private fun row(id: String, rank: Int, trend: List<Double?> = emptyList(), mover: MoverRow? = null, rankOnly: Boolean = false): UsageRow {
        val m = mon(id, rank, 0.2).copy(trend = trend)
        return UsageRow(m, data.speciesById.getValue(id), data.speciesById.getValue(id).name, mover?.copy(mon = m), rankOnly)
    }

    @Test fun tierLettersAreAGradedRampThatKeepsContrast() {
        for (dark in listOf(false, true)) {
            val fills = TIER_NAMES.map { tierSwatch(it, dark).fill }
            assertEquals("every tier has its own colour", fills.size, fills.distinct().size)
            for (t in TIER_NAMES) {
                val s = tierSwatch(t, dark)
                assertTrue("$t dark=$dark", contrast(s.fill, s.ink) >= 4.5)
            }
        }
    }

    @Test fun tierGridFillsTheWidthWithSixOrFiveColumns() {
        assertEquals(6, tierColumns(280f, names = false)) // 360 dp phone: the row after the letter tile
        assertEquals(5, tierColumns(280f, names = true))
        assertEquals(5, tierColumns(240f, names = false)) // narrower: tiles never under 42 dp
        assertEquals(1, tierColumns(20f, names = false))
    }

    @Test fun moversSaysWhenItShowsAnOlderRegulation() {
        assertEquals(
            "Showing M-C (last month with data). M-D movers start after 7 days of live ranks.",
            olderMoversNotice("Reg M-C", "Reg M-D", live = true),
        )
        assertEquals("Showing M-C (last month with data). M-D has no monthly numbers yet.", olderMoversNotice("Reg M-C", "Reg M-D", live = false))
        assertNull(olderMoversNotice("Reg M-D", "Reg M-D", live = true))
        assertNull(olderMoversNotice("Reg M-C", "", live = true)) // the app's regulation not known yet
    }

    @Test fun sparklinesNameTheirFirstAndLastMonth() {
        val months = listOf("2026-06", "2026-07", "2026-08", "2026-09", "2026-10", "2026-11")
        assertEquals("Jun" to "Nov", sparkMonths(listOf(0.1, 0.2, 0.2, 0.3, 0.3, 0.4), months))
        assertEquals("Aug" to "Nov", sparkMonths(listOf(null, null, 0.2, 0.3, 0.3, 0.4), months)) // the line starts at its first month
        assertNull(sparkMonths(listOf(0.1), listOf("2026-11"))) // no line under two months
        assertNull(sparkMonths(listOf(0.1, 0.2), months)) // months that don't match the trend
        val full = listOf(0.1, 0.2, 0.2, 0.3, 0.3, 0.4)
        assertEquals("Jun–Nov", sectionSparkRange(listOf(row("garchomp", 1, full), row("sneasler", 2, full)), months))
        assertNull("lines of different lengths get no shared label", sectionSparkRange(listOf(row("garchomp", 1, full), row("sneasler", 2, listOf(null, null, 0.2, 0.3, 0.3, 0.4))), months))
    }

    @Test fun topRiserSaysUsageAndPointsAgainstLastMonth() {
        assertEquals("33.5% usage · " to "▲ +6.8 pts vs Oct", heroUsageLine(0.335, 0.068, "2026-10"))
        assertEquals("12.0% usage · " to "▼ −1.5 pts", heroUsageLine(0.12, -0.015, null))
    }

    @Test fun libraryTeamsGroupUnderOneHeaderPerEvent() {
        val a = tournament("a", 101, date = "2026-12-21", teams = listOf(team(1, "garchomp"), team(2, "sneasler")))
        val b = tournament("b", 40, date = "2026-12-14", teams = listOf(team(1, "incineroar")))
        val library = libraryTeams(listOf(a, b), data)
        val groups = libraryGroups(library)
        assertEquals(listOf("a" to 2, "b" to 1), groups.map { it.tournament.id to it.teams.size })
        assertEquals("1st · 5–1", libraryRowTitle(library.first())) // the event's name is said once, in its header
        assertEquals("21 Dec · 101 players", eventLine(a))
        assertEquals(listOf("b"), libraryGroups(library.filter { it.tournament.id == "b" }).map { it.tournament.id }) // filtered out: no header
    }

    @Test fun filterChipsUseShortWords() {
        assertEquals("Has", WITH_CHIP)
        assertEquals("Excludes", WITHOUT_CHIP)
        val chips = filterChips(TourFilter().with("sneasler", data).without("garchomp", data), data)
        assertEquals(listOf("Has Sneasler", "Excludes Garchomp"), chips.map { it.label })
    }

    @Test fun usageSetLineLabelsTheShareAsItsSets() {
        val m = mon("garchomp", 1, 0.3, items = listOf(Share("assaultvest", 0.783), Share("lifeorb", 0.1)), moves = listOf(Share("earthquake", 0.95)))
        assertEquals("Assault Vest 78% of its sets", usageSetLine(m, data))
        val movesOnly = mon("garchomp", 1, 0.3, moves = listOf(Share("earthquake", 0.95)))
        assertEquals("Earthquake 95% of its sets", usageSetLine(movesOnly, data))
        assertNull(usageSetLine(mon("garchomp", 1, 0.3), data))
        assertEquals("<1% of its sets", setShareText(0.002))
    }

    @Test fun alsoWatchIsTheNextRisersByRankOnly() {
        val live = MoverRow(mon("x", 1, 0.0), Mover.RISING, 3.0, places = true)
        val risers = listOf(row("garchomp", 9), row("sneasler", 4), row("incineroar", 14, mover = live, rankOnly = true), row("rillaboom", 20), row("pelipper", 2))
        val next = alsoWatch(risers, shown = setOf("pelipper"))
        assertEquals(listOf("sneasler", "garchomp", "incineroar"), next.map { it.id })
        assertEquals("#14 · ▲ 3 places", alsoWatchValue(next.last()))
        assertEquals("#4", alsoWatchValue(next.first()))
        assertFalse("rank only: never a share", next.any { '%' in alsoWatchValue(it) })
    }
}
