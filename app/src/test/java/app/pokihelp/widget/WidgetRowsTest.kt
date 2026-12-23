package app.pokihelp.widget

import app.pokihelp.TestData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetRowsTest {
    private val all = listOf(TestData.garchomp, TestData.gardevoir, TestData.flabebe).associateBy { it.id }
    private val lookup: (String) -> Species? = { all[it] }

    private fun mon(id: String, rank: Int) = UsageMon(id = id, rank = rank, usage = 0.0, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())
    private fun ladder(vararg m: UsageMon) = UsageFormat("f", "Reg M-D", "2026-12", 1500, 0, listOf("2026-12"), pokemon = m.toList())

    @Test fun ordersByRankThenId() {
        val rows = widgetRows(ladder(mon("gardevoir", 2), mon("garchomp", 2), mon("flabebe", 1)), lookup, 5)
        assertEquals(listOf("flabebe", "garchomp", "gardevoir"), rows.map { it.id })
        assertEquals(listOf(1, 2, 2), rows.map { it.rank })
        assertEquals("Flabébé", rows.first().name)
    }

    @Test fun unknownSpeciesAreSkippedAndMaxCaps() {
        val l = ladder(mon("missingmon", 1), mon("garchomp", 2), mon("gardevoir", 3), mon("flabebe", 4))
        assertEquals(listOf("garchomp", "gardevoir"), widgetRows(l, lookup, 2).map { it.id })
        assertEquals(3, widgetRows(l, lookup, 10).size)
    }

    @Test fun duplicatesAppearOnce() {
        assertEquals(listOf("garchomp"), widgetRows(ladder(mon("garchomp", 1), mon("garchomp", 2)), lookup, 5).map { it.id })
    }

    @Test fun nonPositiveMaxIsEmpty() {
        assertEquals(emptyList<WidgetRow>(), widgetRows(ladder(mon("garchomp", 1)), lookup, 0))
    }

    private val today = LocalDate.of(2026, 12, 23)

    @Test fun freshDateLine() {
        assertEquals("updated 22 Dec 2026", widgetUpdatedLine("2026-12-22", today))
        assertEquals("updated 23 Dec 2026", widgetUpdatedLine("2026-12-23", today))
    }

    @Test fun oldDateLineSaysHowOld() {
        assertEquals("updated 20 Dec 2026 · 3 days old", widgetUpdatedLine("2026-12-20", today))
        assertEquals("updated 21 Dec 2026 · 2 days old", widgetUpdatedLine("2026-12-21", today))
        assertEquals("updated 22 Dec 2026", widgetUpdatedLine("2026-12-22T09:45:36Z", today))
    }

    @Test fun badOrMissingDate() {
        assertNull(widgetUpdatedLine(null, today))
        assertNull(widgetUpdatedLine("", today))
        assertEquals("updated soon", widgetUpdatedLine("soon", today))
    }

    @Test fun creditIsExact() {
        assertEquals("Battle data provided by Pokémon Champions Battle Data", BATTLE_DATA_CREDIT)
        assertEquals(BATTLE_DATA_CREDIT, WIDGET_CREDIT)
    }

    @Test fun rowsFitTheRealHeight() {
        assertEquals(1, rowsThatFit(110f)) // the 3x2 minimum keeps the footer (and the 12 x 8 dp padding) and one row
        assertEquals(1, rowsThatFit(110f, 1.3f)) // large text: fewer rows, footer whole
        assertEquals(3, rowsThatFit(150f))
        assertEquals(4, rowsThatFit(180f))
        assertEquals(1, rowsThatFit(40f)) // never under one
        assertEquals(8, rowsThatFit(900f))
    }

    @Test fun footerAlwaysFitsBesideRows() {
        for (h in listOf(110f, 130f, 150f, 180f, 250f)) for (fs in listOf(1f, 1.15f, 1.3f, 1.5f)) {
            val n = rowsThatFit(h, fs)
            val fixed = 18f + (13f + 3 * 11.5f) * fs
            assertTrue("h=$h fs=$fs", n == 1 || fixed + n * ROW_DP <= h + 0.01f)
        }
    }
}
