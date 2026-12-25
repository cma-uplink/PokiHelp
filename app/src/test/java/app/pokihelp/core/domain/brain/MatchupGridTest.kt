package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.meta
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.sun
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Matchup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchupGridTest {
    // --- Hits to KO at the top roll ---

    @Test fun hitsCountFromTheTopRoll() {
        assertEquals(1, hitsAtMax(100.0))
        assertEquals(1, hitsAtMax(140.0))
        assertEquals(2, hitsAtMax(99.9))
        assertEquals(2, hitsAtMax(50.0))
        assertEquals(3, hitsAtMax(49.9))
        assertEquals(3, hitsAtMax(100.0 / 3)) // 33.33…% is three hits, not four
        assertEquals(4, hitsAtMax(25.0))
        assertEquals(5, hitsAtMax(20.0))
        assertNull(hitsAtMax(19.9)) // more than five hits: no KO to count
        assertNull(hitsAtMax(0.0))
    }

    // --- Tones ---

    @Test fun anOhkoIsStrongUnlessTheyOhkoFirstOrOnATie() {
        assertEquals(GridTone.STRONG, gridTone(120.0, 40.0, Order.LAST))
        assertEquals(GridTone.STRONG, gridTone(100.0, 100.0, Order.FIRST))
        assertEquals(GridTone.EVEN, gridTone(100.0, 100.0, Order.TIE))
        assertEquals(GridTone.WEAK, gridTone(100.0, 100.0, Order.LAST))
    }

    @Test fun aTwoHitKoIsStrongWhenTheyCannotTwoHitYou() {
        assertEquals(GridTone.STRONG, gridTone(60.0, 45.0, Order.LAST))
        assertEquals(GridTone.STRONG, gridTone(60.0, 0.0, Order.LAST))
        assertEquals(GridTone.GOOD, gridTone(60.0, 55.0, Order.FIRST)) // both 2HKO, you move first
        assertEquals(GridTone.BAD, gridTone(60.0, 55.0, Order.LAST)) // both 2HKO, they move first
        assertEquals(GridTone.EVEN, gridTone(60.0, 55.0, Order.TIE))
    }

    @Test fun theMirrorOfStrongIsWeak() {
        assertEquals(GridTone.WEAK, gridTone(40.0, 120.0, Order.FIRST))
        assertEquals(GridTone.WEAK, gridTone(45.0, 60.0, Order.FIRST))
        assertEquals(GridTone.WEAK, gridTone(0.0, 60.0, Order.FIRST))
    }

    @Test fun slowerKosAreGoodOrBad() {
        assertEquals(GridTone.GOOD, gridTone(40.0, 30.0, Order.LAST)) // 3 hits against 4
        assertEquals(GridTone.GOOD, gridTone(30.0, 0.0, Order.LAST)) // they do nothing
        assertEquals(GridTone.BAD, gridTone(30.0, 40.0, Order.FIRST))
        assertEquals(GridTone.GOOD, gridTone(30.0, 30.0, Order.FIRST))
        assertEquals(GridTone.BAD, gridTone(30.0, 30.0, Order.LAST))
    }

    @Test fun neitherKoingIsEven() {
        assertEquals(GridTone.EVEN, gridTone(10.0, 15.0, Order.FIRST))
        assertEquals(GridTone.EVEN, gridTone(0.0, 0.0, Order.LAST))
    }

    @Test fun everyToneHasAWordAndAGlyphCount() {
        assertEquals(listOf("Strong", "Good", "Even", "Bad", "Weak"), GridTone.entries.map { it.label })
        assertEquals(listOf(2, 1, 0, 1, 2), GridTone.entries.map { it.arrows })
    }

    // --- Who moves first ---

    @Test fun priorityThenSpeedThenTrickRoom() {
        assertEquals(Order.FIRST, duelOrder(0, 0, 120, 100, trickRoom = false))
        assertEquals(Order.LAST, duelOrder(0, 0, 120, 100, trickRoom = true))
        assertEquals(Order.LAST, duelOrder(0, 0, 80, 100, trickRoom = false))
        assertEquals(Order.FIRST, duelOrder(0, 0, 80, 100, trickRoom = true))
        assertEquals(Order.TIE, duelOrder(0, 0, 100, 100, trickRoom = false))
        assertEquals(Order.TIE, duelOrder(0, 0, 100, 100, trickRoom = true))
        // Priority goes first, Trick Room or not.
        assertEquals(Order.FIRST, duelOrder(1, 0, 50, 100, trickRoom = false))
        assertEquals(Order.FIRST, duelOrder(1, 0, 150, 100, trickRoom = true))
        assertEquals(Order.LAST, duelOrder(0, 2, 150, 100, trickRoom = false))
    }

    // --- The grid from a board ---

    private fun hit(id: String, min: Double, max: Double) = DuelHit(id, null, 1.0, 0, min, max)
    private fun result(mine: DuelHit?, theirs: DuelHit?, order: Order, trOrder: Order = order) =
        DuelResult(mine, theirs, order, Matchup.SPEED_TIE, trOrder = trOrder)

    @Test fun theGridReadsEveryDuelAndTrickRoomSwapsTheOrder() {
        val board = DuelBoard(
            mine = listOf(0, 2), opp = listOf(0, 1),
            cells = listOf(
                listOf(result(hit("earthquake", 85.0, 101.0), hit("woodhammer", 40.0, 47.0), Order.FIRST, Order.LAST), result(null, hit("surf", 30.0, 36.0), Order.LAST, Order.FIRST)),
                listOf(result(hit("flamethrower", 30.0, 36.0), null, Order.TIE), result(hit("moonblast", 50.0, 60.0), hit("closecombat", 90.0, 106.0), Order.LAST, Order.FIRST)),
            ),
        )
        val g = matchupGrid(board)!!
        assertEquals(listOf(0, 2), g.rows)
        assertEquals(listOf(0, 1), g.cols)
        val c = g.cells[0][0]
        assertEquals(GridTone.STRONG, c.tone)
        assertEquals(Order.FIRST, c.order)
        assertEquals(GridSide("earthquake", 85.0, 101.0), c.mine)
        assertEquals(GridSide("woodhammer", 40.0, 47.0), c.theirs)
        assertNull(g.cells[0][1].mine)
        assertEquals(GridTone.BAD, g.cells[0][1].tone) // 3 hits against nothing
        assertEquals(GridTone.GOOD, g.cells[1][0].tone)
        assertEquals(GridTone.WEAK, g.cells[1][1].tone)

        val tr = matchupGrid(board, trickRoom = true)!!
        assertEquals(Order.LAST, tr.cells[0][0].order)
        assertEquals(GridTone.STRONG, tr.cells[0][0].tone) // the OHKO still lands: they cannot OHKO back
        assertEquals(Order.FIRST, tr.cells[1][1].order)
        assertEquals(GridTone.WEAK, tr.cells[1][1].tone) // 2 hits against 1: moving first does not save it
    }

    @Test fun noFoeOrNoneOfYoursHidesTheGrid() {
        assertNull(matchupGrid(null))
        assertNull(matchupGrid(DuelBoard(listOf(0, 1), emptyList(), listOf(emptyList(), emptyList()))))
        assertNull(matchupGrid(DuelBoard(emptyList(), listOf(0), emptyList())))
    }

    @Test fun theSpokenLineSaysTheToneAndTheOrder() {
        assertEquals("Garchomp vs Rillaboom: Strong, you move first", gridSpoken("Garchomp", "Rillaboom", GridTone.STRONG, Order.FIRST))
        assertEquals("Garchomp vs Rillaboom: Bad, they move first", gridSpoken("Garchomp", "Rillaboom", GridTone.BAD, Order.LAST))
        assertEquals("Garchomp vs Rillaboom: Even, speed tie", gridSpoken("Garchomp", "Rillaboom", GridTone.EVEN, Order.TIE))
        assertEquals("You move first", orderLine(Order.FIRST))
        assertEquals("They move first", orderLine(Order.LAST))
        assertEquals("Speed tie", orderLine(Order.TIE))
    }

    // --- Through the planner ---

    @Test fun thePlanCarriesItsBoardForEveryPair() {
        val p = brain().bringFour(sun, meta[1].slots)
        val board = assertNotNull(p.board).let { p.board!! }
        assertEquals(sun.indices.filter { sun[it].speciesId != null }, board.mine)
        assertEquals(meta[1].slots.indices.toList(), board.opp)
        assertTrue(board.cells.all { it.size == board.opp.size })
        val g = matchupGrid(board)!!
        assertEquals(6, g.rows.size)
        assertEquals(6, g.cols.size)
        // The percentages come from the same calc as the duel: a move that KOs in one use reaches 100% at the top roll.
        board.cells.flatten().mapNotNull { it.mine }.forEach { h ->
            assertTrue(h.minPercent <= h.maxPercent)
            if (h.uses == 1) assertTrue("${h.moveId} ${h.maxPercent}", h.maxPercent >= 100.0)
        }
        assertTrue(p.alternatives.all { it.board == null })
    }

    @Test fun underTrickRoomEverySquareFlipsWhoMovesFirst() {
        val board = brain().bringFour(sun, meta[1].slots).board!!
        val plain = matchupGrid(board)!!
        val tr = matchupGrid(board, trickRoom = true)!!
        var flipped = 0
        board.cells.forEachIndexed { r, row ->
            row.forEachIndexed { c, d ->
                // Same priority on both best moves: Speed decides, and Trick Room reverses it (a tie stays a tie).
                if ((d.mine?.priority ?: 0) != (d.theirs?.priority ?: 0)) return@forEachIndexed
                val want = when (plain.cells[r][c].order) { Order.FIRST -> Order.LAST; Order.LAST -> Order.FIRST; Order.TIE -> Order.TIE }
                assertEquals("square $r,$c", want, tr.cells[r][c].order)
                if (want != Order.TIE) flipped++
                assertEquals(gridTone(tr.cells[r][c].mine?.maxPercent ?: 0.0, tr.cells[r][c].theirs?.maxPercent ?: 0.0, want), tr.cells[r][c].tone)
            }
        }
        assertTrue(flipped > 0)
    }

    private val trickRoomFour = listOf(
        mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect"),
        mon("torkoal", "eruption", "heatwave", "protect", ability = "drought"),
        mon("incineroar", "fakeout", "flareblitz", "knockoff", "protect"),
        mon("rillaboom", "fakeout", "woodhammer", "protect"),
    )

    @Test fun aBringBuiltForTrickRoomOpensTheGridUnderIt() {
        // A Trick Room setter and two or more slow members in the bring: the team's speed plan is Trick Room.
        assertTrue(brain().bringFour(six(*trickRoomFour.toTypedArray()), meta[1].slots).trickRoom)
        // No setter, or a setter with one slow partner: the grid opens with Speed as it is.
        val noSetter = trickRoomFour.mapIndexed { i, s -> if (i == 0) mon("hatterene", "dazzlinggleam", "psychic", "protect") else s }
        assertFalse(brain().bringFour(six(*noSetter.toTypedArray()), meta[1].slots).trickRoom)
        val fast = listOf(trickRoomFour[0], mon("garchomp", "earthquake", "dragonclaw", "protect"), mon("dragapult", "dragondarts", "protect"), trickRoomFour[3])
        assertFalse(brain().bringFour(six(*fast.toTypedArray()), meta[1].slots).trickRoom)
        assertFalse(brain().bringFour(sun, meta[1].slots).trickRoom)
    }

    @Test fun fewerFoesShrinkTheGrid() {
        val p = brain().bringFour(sun, listOf(TeamSlot("garchomp"), TeamSlot(), TeamSlot("pelipper")))
        val g = matchupGrid(p.board)!!
        assertEquals(listOf(0, 2), g.cols)
        assertEquals(6, g.rows.size)
    }
}
