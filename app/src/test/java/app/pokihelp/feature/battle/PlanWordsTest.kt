package app.pokihelp.feature.battle

import app.pokihelp.boards.BattleFixtures
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.brain.GridCell
import app.pokihelp.core.domain.brain.GridSide
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Matchup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The short lines of Battle plan and Meta check say what the plan's own duels and reasons say, and nothing else. */
class PlanWordsTest {
    private val f = BattleFixtures
    private val data = f.data
    private val plan = f.plan.plan!!
    private val foe: (Int) -> String? = { f.sunSlots.getOrNull(it)?.let { s -> nameOf(data, s) } }
    private val grid = matchupGrid(plan.board, plan.trickRoom)!!

    @Test fun aBringLineCountsTheSquaresOfItsOwnRow() {
        for (slot in plan.bring) {
            val row = grid.cells[grid.rows.indexOf(slot)]
            val won = grid.cols.indices.filter { row[it].tone.won }
            val line = bringShort(data, plan, slot, f.rain.slots, foe)
            assertTrue(line, line.isNotBlank() && !line.endsWith("…") && "%" !in line)
            Regex("(\\d+) of their (\\d+)").find(line)?.let { m ->
                assertEquals(line, listOf(won.size, grid.cols.size), m.groupValues.drop(1).map(String::toInt))
            }
            // A foe named as beaten is a square won.
            Regex("[Bb]eats (.+)").find(line)?.groupValues?.get(1)?.split(", ")?.filter { n -> f.sunSlots.any { nameOf(data, it) == n } }
                ?.forEach { n -> assertTrue("$line: $n", won.any { foe(grid.cols[it]) == n }) }
        }
    }

    @Test fun leadBackAndHomeAreTheirWholeReasonsShortened() {
        val lead = leadShort(plan)!!
        assertTrue(lead, lead[0].isUpperCase() && ";" !in lead)
        val back = backShort(plan)
        if (back != null) for (n in back.removePrefix("Beat ").removeSuffix(" under Trick Room").split(" and ")) assertTrue(back, f.sunSlots.any { nameOf(data, it) == n })
        val home = f.rain.slots.indices.filter { it !in plan.bring }
        val line = homeShort(plan, home, foe)
        val board = plan.board!!
        Regex("lose to (.+)").find(line)?.groupValues?.get(1)?.let { n ->
            val c = board.opp.indexOfFirst { foe(it) == n }
            assertTrue(line, home.all { board.cells[board.mine.indexOf(it)][c].let { d -> if (plan.trickRoom) d.trMatchup else d.matchup } == Matchup.LOSES })
        }
        assertFalse("%" in line)
    }

    @Test fun theirLikelyLeadIsTwoOfTheirsWithItsJobs() {
        assertEquals(2, plan.foeLead.size)
        assertTrue(plan.foeLead.all { it in f.sunSlots.indices })
        assertTrue(foeLeadShort(plan).startsWith("Their "))
        assertEquals("Their strongest pair", foeLeadShort(plan.copy(foeLeadJobs = emptyList())))
        // Four of theirs or fewer known: nothing to guess from.
        assertTrue(f.brain.bringFour(f.rain.slots, f.sunSlots.take(2)).foeLead.isEmpty())
    }

    @Test fun aSquareSaysBothHitsAndWhoIsFirst() {
        val cell = GridCell(GridTone.GOOD, Order.FIRST, GridSide("earthquake", 85.2, 101.4), GridSide("woodhammer", 40.0, 47.5), 253, 152)
        assertEquals("Earthquake 85–101%, its Wood Hammer 40–47%", squareHits(data, cell))
        assertEquals("No damaging move, it has no damaging move", squareHits(data, cell.copy(mine = null, theirs = null)))
        assertEquals("A first · 253 vs 152", squareOrder("A", "B", cell, trickRoom = false))
        assertEquals("B first · priority", squareOrder("A", "B", cell.copy(order = Order.LAST), trickRoom = false))
        assertEquals("B first · 253 vs 152", squareOrder("A", "B", cell.copy(order = Order.LAST), trickRoom = true))
        assertEquals("Speed tie · 100 vs 100", squareOrder("A", "B", cell.copy(order = Order.TIE, mySpeed = 100, theirSpeed = 100), trickRoom = false))
        assertEquals("A first", squareOrder("A", "B", cell.copy(mySpeed = 0, theirSpeed = 0), trickRoom = false))
        assertEquals(listOf("A beats B", "A beats B", "A and B are even", "A loses to B", "A loses to B"), GridTone.entries.map { squareTitle("A", "B", it) })
    }

    @Test fun trickRoomBlinksOnlyTheSquaresItChanges() {
        val tr = matchupGrid(plan.board, !plan.trickRoom)!!
        val changed = changedSquares(grid, tr)
        for (r in grid.rows.indices) for (c in grid.cols.indices) assertEquals((r to c) in changed, grid.cells[r][c].tone != tr.cells[r][c].tone)
        assertTrue(changedSquares(grid, grid).isEmpty())
    }

    @Test fun underTrickRoomASureAnswerIsOneThatWinsThere() {
        val tr = plan.copy(trickRoom = true)
        val m = MetaMatchup(0, MetaTeam("1st · Cup 1", f.sunSlots), MatchVerdict.EVEN, 0.5, emptyList(), tr)
        val board = plan.board!!
        fun winners(c: Int, trick: Boolean) = board.mine.indices.filter { r -> board.cells[r][c].let { if (trick) it.trMatchup else it.matchup } == Matchup.WINS }.map { board.mine[it] }
        val sure = sureAnswers(data, listOf(m))
        for (c in board.opp.indices) {
            val a = sure.firstOrNull { it.name == foe(board.opp[c]) }
            if (winners(c, true).size >= 2) assertNull(a) else assertEquals(winners(c, true).singleOrNull(), a!!.only)
        }
        assertTrue("Trick Room changes a winner here", board.opp.indices.any { winners(it, true) != winners(it, false) })
    }

    @Test fun sureAnswersAreReadFromAllSixAndEveryTeam() {
        val m = MetaMatchup(0, MetaTeam("1st · Cup 1", f.sunSlots), MatchVerdict.EVEN, 0.5, emptyList(), plan.copy(trickRoom = false))
        val board = plan.board!!
        val sure = sureAnswers(data, listOf(m, m.copy(index = 1)))
        for (c in board.opp.indices) {
            val winners = board.mine.indices.filter { board.cells[it][c].matchup == Matchup.WINS }.map { board.mine[it] }
            val a = sure.firstOrNull { it.name == foe(board.opp[c]) }
            if (winners.size >= 2) assertNull(a) else { assertEquals(winners.singleOrNull(), a!!.only); assertEquals(2, a.teams) }
        }
        assertEquals(sure.sortedBy { it.only != null }, sure)
        assertEquals("No sure answer to X", sureAnswerLine(SureAnswer(TeamSlot(), "X", 1, null)))
        assertEquals("Only one sure answer to X", sureAnswerLine(SureAnswer(TeamSlot(), "X", 1, 2)))
    }

    @Test fun eventNamesSplitIntoEventAndPlace() {
        assertEquals("Winter Cup 12" to "1st", eventAndPlace("1st · Winter Cup 12"))
        assertEquals("Sun Offense" to null, eventAndPlace("Sun Offense"))
        assertEquals("Cup · Final" to null, eventAndPlace("Cup · Final"))
    }

    @Test fun aSlotKeepsOnlyWhatTheDataHas() {
        val s = f.rain.slots[0]
        assertEquals(s, knownSlot(data, s))
        assertEquals(TeamSlot(), knownSlot(data, s.copy(speciesId = "gone")))
        val cut = knownSlot(data, s.copy(item = "gone", moves = listOf("gone", "protect", null, null)))
        assertNull(cut.item)
        assertEquals(listOf(null, "protect", null, null), cut.moves)
    }
}
