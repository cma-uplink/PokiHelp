package app.pokihelp.feature.regulation

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.LegalIds
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegulationLogicTest {
    @Test fun sinceWhenOpenEnded() = assertEquals("Since 2 Dec 2026", regulationDates("2026-12-02", null))
    @Test fun rangeInOneYear() = assertEquals("9 Sep – 2 Dec 2026", regulationDates("2026-09-09", "2026-12-02"))
    @Test fun rangeJune() = assertEquals("17 Jun – 9 Sep 2026", regulationDates("2026-06-17", "2026-09-09"))
    @Test fun untilWhenNoStart() = assertEquals("Until 17 Jun 2026", regulationDates(null, "2026-06-17"))
    @Test fun unknownWhenNoDates() = assertEquals("Dates not known", regulationDates(null, null))
    @Test fun rangeAcrossYearsShowsBoth() = assertEquals("20 Dec 2026 – 3 Jan 2027", regulationDates("2026-12-20", "2027-01-03"))

    @Test fun changeLineLeavesOutZeros() {
        assertEquals("+32 added", changeLine(32, 0))
        assertEquals("\u22123 removed", changeLine(0, 3))
        assertEquals("+5 added \u00B7 \u22122 removed", changeLine(5, 2))
        assertNull(changeLine(0, 0)); assertNull(changeLine(null, null))
    }

    @Test fun footerDayMatchesTheRows() {
        assertEquals("15 Dec 2026", regulationDay("2026-12-15T15:21:51.440Z"))
        assertEquals("2 Dec 2026", regulationDay("2026-12-02"))
        assertEquals("not-a-date", regulationDay("not-a-date")) // shown as it came, never a crash
    }

    private fun ids(vararg s: String) = LegalIds(species = s.toList())
    private val file = RegulationFile(
        schema = 1, version = 1, generatedAt = "2026-12-15T15:21:51.440Z", source = "src", sourceUrl = "u",
        regulations = listOf(
            Regulation("a", "Reg A", null, "2026-06-17", null, null, ids("x", "y")),
            Regulation("b", "Reg B", "2026-06-17", "2026-09-09", ids("z"), ids("y"), ids("x", "z")),
            Regulation("c", "Reg C", "2026-09-09", null, ids("w", "v"), LegalIds(), ids("x", "z", "w", "v")),
        ),
    )

    @Test fun unknownIdFindsNothing() {
        assertEquals("b", regulationById(file, "b")?.id)
        assertNull(regulationById(file, "zz"))
        assertNull(regulationById(file, null))
    }

    @Test fun rowsNewestFirst() = assertEquals(listOf("c", "b", "a"), regulationRows(file).map { it.id })

    @Test fun onlyNewestOpenEndedIsCurrent() {
        assertEquals(listOf(true, false, false), regulationRows(file).map { it.current })
        val twoOpen = file.copy(regulations = file.regulations.map { if (it.id == "b") it.copy(end = null) else it })
        assertEquals(listOf(true, false, false), regulationRows(twoOpen).map { it.current })
    }

    @Test fun firstHasNoAddedOrRemoved() {
        val a = regulationRows(file).last()
        assertNull(a.added); assertNull(a.removed)
        assertEquals(2, a.legalCount)
    }

    @Test fun countsAreSpeciesSizes() {
        val c = regulationRows(file).first()
        assertEquals(4, c.legalCount); assertEquals(2, c.added); assertEquals(0, c.removed)
        assertEquals("Since 9 Sep 2026", c.dates)
        assertTrue(regulationRows(file)[1].let { it.added == 1 && it.removed == 1 })
    }

    @Test fun theDaysLeftCountFromToday() {
        val p = regulationProgress("2026-12-01", "2026-12-11", LocalDate.of(2026, 12, 9))!!
        assertEquals(2, p.daysLeft)
        assertEquals(0.8f, p.fraction, 0.001f)
        assertEquals(listOf("Last day", "1 day left", "34 days left"), listOf(0, 1, 34).map(::daysLeftText))
        assertNull(regulationProgress("2026-12-01", null, LocalDate.of(2026, 12, 9))) // no end known: no bar
        assertNull(regulationProgress("2026-12-01", "2026-12-11", LocalDate.of(2026, 12, 12))) // over
        assertNull(regulationProgress("2026-12-01", "2026-12-11", LocalDate.of(2026, 11, 30))) // not started
    }

    @Test fun anAnnouncedRegulationIsNotTheCurrentOne() {
        val rows = regulationRows(file, LocalDate.of(2026, 9, 1))
        assertEquals(listOf("c" to true, "b" to false, "a" to false), rows.map { it.id to it.upcoming })
        assertEquals("b", rows.single { it.current }.id)
        assertEquals("c", currentRegulation(file, LocalDate.of(2026, 12, 28))?.id)
    }

    @Test fun namesAreWrittenOut() {
        assertEquals("Regulation M-D", regulationName("Reg M-D"))
        assertEquals("Winter Cup", regulationName("Winter Cup"))
    }

    @Test fun theLegalListHasTheMostUsedFirstThenTheRestByName() {
        val data = RealData.data
        val usage = MetaFixtures.format(MetaFixtures.mon("incineroar", 1, 0.41), MetaFixtures.mon("garchomp", 2, 0.3))
        val rows = legalRows(listOf("weavile", "garchomp", "gone", "abomasnow", "incineroar", "garchomp"), data, usage) { data.speciesById[it]?.name ?: it }
        assertEquals(listOf("incineroar", "garchomp", "abomasnow", "gone", "weavile"), rows.map { it.id })
        assertEquals(listOf(1, 2, null, null, null), rows.map { it.rank })
        assertTrue(rows[0].value!!.endsWith("%"))
        assertEquals("#1", legalRows(listOf("incineroar"), data, usage.copy(rankOnly = true)) { it }.single().value) // live has places only
        assertEquals(listOf("garchomp"), searchLegal(rows, "GARCH").map { it.id })
        assertEquals(rows, searchLegal(rows, " "))
        assertTrue(searchLegal(rows, "zzz").isEmpty())
    }
}
