package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import org.junit.Test

/** Movers: the top riser is the hero, never repeated in the list; what changed; and when there is nothing to compare yet. */
class MoverRowsTest {
    private val data = RealData.data

    private val f = format(
        mon("garchomp", 1, 0.40, 0.30), mon("incineroar", 2, 0.30, 0.25), mon("rillaboom", 3, 0.20, 0.17), mon("sneasler", 4, 0.10, 0.15),
    )
    private val sections get() = moverSections(usageRows(f, data), f)

    @Test fun heroIsTheTopRiserTakenFromTheList() {
        val m = sections
        assertTrue(m.rising.size >= 3)
        val h = heroOf(m)!!
        assertEquals(m.rising.first().id, h.row.id)
        assertEquals(m.rising.drop(1).map { it.id }, h.rest.rising.map { it.id })
        assertEquals(m.falling, h.rest.falling)
    }

    @Test fun noRiserNoHero() = assertNull(heroOf(MoverSections(emptyList(), sections.falling, emptyList())))

    private fun liveRow(rank: Int, places: Double): UsageRow {
        val m = mon("garchomp", rank, 0.0, null)
        return UsageRow(m, data.speciesById.getValue("garchomp"), "Garchomp", MoverRow(m, Mover.RISING, places, places = true), rankOnly = true)
    }

    @Test fun changesHaveASignAndWhetherTheyRose() {
        assertEquals("+3.0" to true, changeOf(sections.rising.first { it.id == "rillaboom" }.mover!!))
        assertEquals("−5.0" to false, changeOf(sections.falling.first { it.id == "sneasler" }.mover!!))
        assertEquals("6" to true, changeOf(liveRow(rank = 4, places = 6.0).mover!!)) // places on the ladder, not points
        assertEquals("New" to null, changeOf(MoverRow(mon("garchomp", 9, 0.02, null), Mover.NEW, 0.02)))
    }

    @Test fun tooEarlyWithoutTwoUpdates() {
        val one = buildMetaState(data, usageFile(doubles = f.copy(months = listOf("2026-11"))), null, doubles = true)
        assertTrue(moversTooEarly(one))
        val two = buildMetaState(data, usageFile(doubles = f.copy(months = listOf("2026-10", "2026-11"))), null, doubles = true)
        assertFalse(moversTooEarly(two))
        assertEquals("Smogon is named: these are not the live ladder's places", "${two.file!!.label} · compared with last month", moversCompare(two))
        assertTrue("Smogon" in moversCompare(two))
        val live = LiveMoverState("2026-12-19", "2026-12-26", sections)
        assertFalse(moversTooEarly(one.copy(liveMovers = live))) // the ladder's own week needs no months
        assertEquals("Compared with the ladder on 19 Dec 2026", moversCompare(one.copy(liveMovers = live)))
    }
}
