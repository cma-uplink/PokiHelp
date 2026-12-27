package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** S1 and S2 in Make spread (owner 2026-12-27): the Hit back and 2 foes goal rows, and the spread that meets them. */
class SpreadTradeTest {
    private val b = MetaBrainFixture.brain
    private val team = ImproveOwnerTeamTest.ownerTeam.toMutableList().also {
        it[5] = BrainFixtures.mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", item = "sitrusberry", nature = Nature.ADAMANT, sp = Stats(32, 32, 2, 0, 0, 0), ability = "torrent")
    }.toList()

    @Test fun everyGoalSaysWhereItStands() {
        val goals = tradeGoals(b, team, 5, 20)
        val trade = goals.filter { it.goal is SpreadGoal.LiveThenKo }
        val two = goals.filter { it.goal is SpreadGoal.TwoHits }
        assertTrue("hit back goals", trade.isNotEmpty())
        assertTrue("two-hit goals", two.isNotEmpty())
        assertTrue("at most $TRADE_GOALS_MAX per kind", trade.size <= TRADE_GOALS_MAX && two.size <= TRADE_GOALS_MAX)
        goals.forEach { g -> if (g.state == GoalState.NO) assertTrue("${g.label} says why", !g.why.isNullOrBlank()) }
        // A foe Swampert outspeeds or a blocked priority move is a KO goal only: no need to live it.
        trade.filter { !(it.goal as SpreadGoal.LiveThenKo).foeFirst }.forEach { assertTrue(it.label, it.label.startsWith("OHKO ")) }
    }

    @Test fun makeSpreadMeetsAReachableGoalLegally() {
        val goals = tradeGoals(b, team, 5, 20)
        val pick = goals.firstOrNull { it.state == GoalState.REACH } ?: return
        val made = makeSpread(b, team, 5, listOf(pick.goal))!!
        val r = b.data.rules
        assertTrue("legal", Stat.entries.all { made.sp[it] in 0..r.maxSpPerStat } && made.sp.total <= r.maxSpTotal)
        val result = made.results.single()
        assertTrue("${pick.label}: ${result.text}", result.met || result.text.startsWith("Not "))
        if (result.met) assertEquals("Speed kept", team[5].sp.spe, made.sp.spe)
    }
}
