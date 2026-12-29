package app.pokihelp.widget

import app.pokihelp.TestData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test fun theDateIsShortAndSaysWhenItIsOld() {
        assertEquals(WidgetDate("22 Dec"), widgetDate("2026-12-22", today))
        assertEquals(WidgetDate("22 Dec"), widgetDate("2026-12-22T09:45:36Z", today))
        assertEquals(WidgetDate("2 days old", old = true), widgetDate("2026-12-21", today))
        assertEquals(WidgetDate("3 days old", old = true), widgetDate("2026-12-20", today))
        assertNull(widgetDate(null, today))
        assertNull(widgetDate("", today))
        assertEquals(WidgetDate("soon"), widgetDate("soon", today))
    }

    /** Places, by the Live movers' rule, against ranks at least a week old. Never a percentage. */
    @Test fun movesArePlacesInAWeek() {
        val live = LiveRankings(ladder(mon("flabebe", 1), mon("garchomp", 2), mon("gardevoir", 3)), "2026-12-23", builtAt = 0)
        val then = mapOf("garchomp" to 1, "gardevoir" to 2, "flabebe" to 3)
        assertEquals(mapOf("flabebe" to 2, "garchomp" to -1, "gardevoir" to -1), widgetPlaces(live, listOf(RankSnapshot("2026-12-15", then))))
        assertEquals(emptyMap<String, Int>(), widgetPlaces(live, listOf(RankSnapshot("2026-12-20", then)))) // too young
        assertEquals(2, widgetRows(live.format, lookup, 5, mapOf("flabebe" to 2)).first().places)
        assertEquals(listOf("+2", "−1", null, null), listOf(2, -1, 0, null).map(::widgetMove))
        assertEquals(listOf(", up 2 places", ", down 1 place", "", ""), listOf(2, -1, 0, null).map(::widgetMoveSpoken))
    }

    @Test fun creditIsExact() {
        assertEquals("Battle data provided by Pokémon Champions Battle Data", BATTLE_DATA_CREDIT)
        assertEquals(BATTLE_DATA_CREDIT, WIDGET_CREDIT)
    }

    @Test fun fitsTheDesignsTwoSizes() {
        assertEquals(WidgetFit(compact = false, padH = 12, padV = 8, sprite = 40, columns = 5, rows = 1), widgetFit(328f, 112f))
        assertEquals(WidgetFit(compact = true, padH = 8, padV = 2, sprite = 32, columns = 5, rows = 1), widgetFit(328f, 68f))
        assertEquals(2, widgetFit(328f, 190f).rows)
        assertEquals(WIDGET_MAX, widgetFit(400f, 900f).count)
        assertEquals(3, widgetFit(180f, 112f).columns)
    }

    /** The whole credit is never cut: pictures shrink and columns go first, then the header. */
    @Test fun everythingFitsAtEverySizeAndTextSize() {
        for (w in listOf(180f, 250f, 328f, 420f)) for (h in listOf(68f, 80f, 112f, 130f, 180f, 250f)) for (fs in listOf(1f, 1.15f, 1.3f)) {
            val f = widgetFit(w, h, fs)
            val cell = if (f.compact) maxOf(f.sprite.toFloat(), if (f.moves) 33 * fs else 18 * fs) else f.sprite + 4 + 18 * fs
            val used = 2 * f.padV + (if (f.header) 18 * fs else 0f) + widgetCreditLines(w, fs, f.padH) * 12f * fs + f.rows * cell
            assertTrue("w=$w h=$h fs=$fs used=$used", used <= h + 0.01f)
            if (fs == 1f && w >= 250f) assertTrue("w=$w h=$h", f.header)
        }
    }

    /** The new look's pill: the format and the regulation without "Reg ", as the top bar's pill says it. */
    @Test fun pillSaysFormatAndShortRegulation() {
        assertEquals("Doubles · M-D", widgetPillText("Doubles", "Reg M-D"))
        assertEquals("Singles", widgetPillText("Singles", null))
        assertEquals("Singles", widgetPillText("Singles", "Reg "))
    }
}
