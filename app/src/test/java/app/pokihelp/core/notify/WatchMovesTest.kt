package app.pokihelp.core.notify

import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.data.meta.MetaFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WatchMovesTest {
    private val today = LocalDate.of(2026, 12, 23)
    private fun ranks(vararg ids: String) = ids.mapIndexed { i, id -> id to i + 1 }.toMap()
    private fun snap(day: String, vararg ids: String) = RankSnapshot(day, ranks(*ids))
    private val name = { id: String -> id.replaceFirstChar { it.uppercase() } }

    @Test fun placesMovedRenumbersAmongSharedSpecies() {
        // "new" is ranked 1 now but is absent from the base: it must not push everyone down.
        val moved = placesMoved(mapOf("new" to 1, "a" to 2, "b" to 3, "c" to 4), ranks("a", "b", "c"))
        assertEquals(setOf("a", "b", "c"), moved.keys)
        assertTrue(moved.values.all { it == 0 })
    }

    @Test fun placesMovedSignAndSize() {
        val moved = placesMoved(ranks("c", "a", "b"), ranks("a", "b", "c"))
        assertEquals(2, moved["c"]); assertEquals(-1, moved["a"]); assertEquals(-1, moved["b"])
    }

    private val base = snap("2026-12-20", "a", "b", "c", "d", "e", "f")

    @Test fun threePlacesIsEnoughTwoIsNot() {
        val now = ranks("d", "a", "b", "c", "e", "f") // d up 3, others down 1
        assertEquals(listOf(WatchMove("d", 3)), dailyWatchMoves(now, listOf(base), today, setOf("d", "a"), emptyMap()))
        val two = ranks("c", "a", "b", "d", "e", "f") // c up 2
        assertEquals(emptyList<WatchMove>(), dailyWatchMoves(two, listOf(base), today, setOf("c"), emptyMap()))
    }

    @Test fun baseTooYoungOrMissing() {
        val now = ranks("d", "a", "b", "c", "e", "f")
        assertEquals(emptyList<WatchMove>(), dailyWatchMoves(now, listOf(snap("2026-12-22", "a", "b", "c", "d", "e", "f")), today, setOf("d"), emptyMap()))
        assertEquals(emptyList<WatchMove>(), dailyWatchMoves(now, emptyList(), today, setOf("d"), emptyMap()))
        assertEquals(emptyList<WatchMove>(), dailyWatchMoves(now, listOf(RankSnapshot("2026-12-20", emptyMap())), today, setOf("d"), emptyMap()))
    }

    @Test fun usesNewestSnapshotAtLeastTwoDaysOld() {
        val old = snap("2026-12-10", "d", "a", "b", "c", "e", "f")
        val now = ranks("d", "a", "b", "c", "e", "f")
        // newest eligible is base (12-20), where d is 4th: moved up 3.
        assertEquals(listOf(WatchMove("d", 3)), dailyWatchMoves(now, listOf(old, base), today, setOf("d"), emptyMap()))
    }

    @Test fun repeatSuppressionSameDirectionOnly() {
        val now = ranks("d", "a", "b", "c", "e", "f")
        val sent = mapOf("d:up" to LocalDate.of(2026, 12, 21)) // 2 days ago
        assertEquals(emptyList<WatchMove>(), dailyWatchMoves(now, listOf(base), today, setOf("d"), sent))
        val old = mapOf("d:up" to LocalDate.of(2026, 12, 20)) // 3 days ago: allowed again
        assertEquals(1, dailyWatchMoves(now, listOf(base), today, setOf("d"), old).size)
        val otherWay = mapOf("d:down" to LocalDate.of(2026, 12, 22))
        assertEquals(1, dailyWatchMoves(now, listOf(base), today, setOf("d"), otherWay).size)
    }

    @Test fun sortedBySizeThenId() {
        val b = RankSnapshot("2026-12-20", ranks("a", "b", "c", "d", "e", "f", "g", "h"))
        val now = ranks("e", "f", "a", "b", "c", "d", "g", "h") // e,f up 4; a,b,c,d down 2
        val m = dailyWatchMoves(now, listOf(b), today, setOf("e", "f", "a"), emptyMap())
        assertEquals(listOf(WatchMove("e", 4), WatchMove("f", 4)), m)
    }

    @Test fun watchedFilter() {
        val now = ranks("d", "a", "b", "c", "e", "f")
        assertEquals(emptyList<WatchMove>(), dailyWatchMoves(now, listOf(base), today, setOf("zzz"), emptyMap()))
    }

    @Test fun watchTextCapsNames() {
        val ms = listOf(WatchMove("garchomp", 4), WatchMove("rillaboom", -3), WatchMove("a", 3), WatchMove("b", 3))
        val now = mapOf("garchomp" to 4, "rillaboom" to 9)
        assertEquals("#4, up 4 places · Rillaboom −3 · A +3 · 1 more", watchText(ms, now, name))
        assertEquals("#4, up 4 places · Rillaboom −3", watchText(ms.take(2), now, name))
        assertEquals("#9, down 3 places", watchText(ms.subList(1, 2), now, name))
        assertEquals("up 1 place", watchText(listOf(WatchMove("b", 1)), now, name))
    }

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = ZonedDateTime.of(y, m, d, h, min, 0, 0, ZoneId.of("UTC"))

    @Test fun weeklyDueCases() {
        assertFalse(weeklyDue(at(2026, 12, 27, 12, 0), "2026-W52")) // Sunday, already sent this week
        assertFalse(weeklyDue(at(2026, 12, 28, 8, 59), "2026-W52")) // Monday before 09:00 (W53)
        assertTrue(weeklyDue(at(2026, 12, 28, 9, 0), "2026-W52"))
        assertFalse(weeklyDue(at(2026, 12, 29, 9, 0), "2026-W53")) // same week twice
        assertTrue(weeklyDue(at(2027, 1, 4, 9, 0), "2026-W53")) // 2027-W01
        assertFalse(weeklyDue(at(2026, 12, 28, 9, 0), null)) // first run after enabling waits
    }

    private fun row(id: String, kind: Mover, d: Double) = MoverRow(mon(id, 1, 0.1), kind, d, places = true)

    @Test fun weeklySummary() {
        val rows = listOf(row("a", Mover.RISING, 5.0), row("b", Mover.RISING, 4.0), row("c", Mover.RISING, 3.0), row("d", Mover.RISING, 3.0),
            row("e", Mover.FALLING, -3.0), row("n", Mover.NEW, 0.0))
        assertEquals("A +5 · B +4 · C +3 · E −3", weeklySummary(rows, name))
        assertEquals("E −3", weeklySummary(rows.filter { it.kind == Mover.FALLING }, name))
        assertNull(weeklySummary(rows.filter { it.kind == Mover.NEW }, name))
        assertNull(weeklySummary(emptyList(), name))
        assertEquals("A +6.8", weeklySummary(listOf(MoverRow(mon("a", 1, 0.1), Mover.RISING, 0.068)), name)) // Smogon: share points
    }

    @Test fun watchedSetUnionsFavouritesAndTeamMembers() {
        val t = app.pokihelp.core.data.Team("t", "T", slots = listOf(app.pokihelp.core.data.TeamSlot(speciesId = "x"), app.pokihelp.core.data.TeamSlot()))
        assertEquals(setOf("fav", "x"), watchedSet(setOf("fav"), listOf(t)))

    }
}
