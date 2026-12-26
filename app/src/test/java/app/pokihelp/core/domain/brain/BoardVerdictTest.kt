package app.pokihelp.core.domain.brain

import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Matchup
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 2, item 2: the Meta check verdict read from a plan's duels. */
class BoardVerdictTest {
    private fun cell(m: Matchup) = DuelResult(null, null, Order.TIE, m)

    /** [rows]: one row of matchups per brought member (team slots 0..n-1); columns are their slots 0, 2, 4... */
    private fun plan(vararg rows: List<Matchup>): BringPlan {
        val board = DuelBoard(rows.indices.toList(), rows[0].indices.map { it * 2 }, rows.map { r -> r.map(::cell) })
        return BringPlan(rows.indices.toList(), emptyList(), emptyList(), 0.0, emptyList(), emptyList(), emptyList(), board = board)
    }

    private val w = Matchup.WINS
    private val l = Matchup.LOSES
    private val t = Matchup.SPEED_TIE

    @Test fun everyFoeBeatenTwiceIsGood() {
        val v = boardVerdict(plan(listOf(w, w), listOf(w, w), listOf(l, l), listOf(l, l)))
        assertEquals(MatchVerdict.GOOD, v.verdict)
        assertEquals(1.0, v.value, 1e-9)
        assertEquals(emptyList<Int>(), v.unanswered)
    }

    @Test fun unansweredThinAndLosersAreNamed() {
        // Foe 0 (slot 0): one answer; foe 1 (slot 2): none; foe 2 (slot 4): a win and a tie, 1.5 answers. Members 2 and 3 lose to all three.
        val v = boardVerdict(plan(listOf(w, l, w), listOf(l, l, t), listOf(l, l, l), listOf(l, l, l)))
        assertEquals(listOf(2), v.unanswered)
        assertEquals(listOf(0, 4), v.thin)
        assertEquals(listOf(2, 3), v.losers)
        // Mean level (0.6 + 0 + 0.6) / 3 = 0.4, less 0.3 x 2/4.
        assertEquals(0.4 - 0.15, v.value, 1e-9)
        assertEquals(MatchVerdict.BAD, v.verdict)
    }

    @Test fun theThresholdsSplitGoodEvenBad() {
        // Two foes: one fully answered, one thin: (1 + 0.6) / 2 = 0.8, Good; one fully, one none: 0.5, Even.
        assertEquals(MatchVerdict.GOOD, boardVerdict(plan(listOf(w, w), listOf(w, l))).verdict)
        assertEquals(MatchVerdict.EVEN, boardVerdict(plan(listOf(w, l), listOf(w, l))).verdict)
    }

    @Test fun noBoardIsEven() {
        val v = boardVerdict(BringPlan(listOf(0, 1), listOf(0), listOf(1), 0.0, emptyList(), emptyList(), emptyList()))
        assertEquals(MatchVerdict.EVEN, v.verdict)
        assertEquals(0.5, v.value, 1e-9)
    }
}
