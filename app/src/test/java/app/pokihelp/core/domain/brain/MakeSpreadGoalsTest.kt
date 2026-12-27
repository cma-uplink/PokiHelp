package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Make spread's goals (owner bug report on 0.43.0, 2026-12-27): Mega Meganium on the owner's Trick Room team showed only two Survive
 * chips, no Move before row and no KO row. The goal list offered only goals that were neither met already nor out of reach (and 8 per
 * kind at most), so a Meganium already at 0 Speed (slower than every threat it can be) and 32 SpA (every KO it can reach, it has)
 * had no Speed or KO goal at all, and the dialog dropped empty rows. Now every kind lists every top threat, each met, reachable, or
 * impossible with why.
 */
class MakeSpreadGoalsTest {
    private val b = MetaBrainFixture.brain
    private val team = ImproveOwnerTeamTest.ownerTeam.toMutableList().also {
        it[0] = it[0].copy(nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0))
        it[5] = BrainFixtures.mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", item = "sitrusberry", nature = Nature.ADAMANT, sp = Stats(32, 32, 2, 0, 0, 0), ability = "torrent")
    }.toList()

    @Test fun megaMeganiumAtMinimumSpeedHasAllThreeKinds() {
        val goals = spreadGoals(b, team, 0, 20)
        val survive = goals.filter { it.goal is SpreadGoal.Survive }
        val speed = goals.filter { it.goal is SpreadGoal.Outspeed }
        val ko = goals.filter { it.goal is SpreadGoal.Ko }
        assertTrue("survive goals", survive.size >= 15)
        assertTrue("move before goals", speed.size >= 15)
        assertTrue("KO goals", ko.size >= 15)
        // Trick Room: moving before means being slower; at 0 Speed, all it can be slower than, it already is.
        assertTrue(speed.all { (it.goal as SpreadGoal.Outspeed).mode == SpeedMode.TRICK_ROOM })
        assertTrue(speed.none { it.state == GoalState.REACH })
        assertTrue(speed.any { it.state == GoalState.MET })
        // 32 SpA already: every KO it can reach is met.
        assertTrue(ko.any { it.state == GoalState.MET })
        assertTrue(ko.none { it.state == GoalState.REACH })
        // Impossible goals say why.
        goals.filter { it.state == GoalState.NO }.forEach { assertTrue(it.label, !it.why.isNullOrBlank()) }
        val dire = survive.first { it.chip == "Sneasler" }
        assertEquals(GoalState.NO, dire.state)
        assertTrue(dire.why!!, dire.why!!.startsWith("No spread survives Sneasler's") && dire.why!!.endsWith("4× weak"))
        // Reachable first, then met, then impossible, within a kind.
        listOf(survive, speed, ko).forEach { k -> assertEquals(k.sortedBy { it.state.ordinal }, k) }
    }

    @Test fun theFixtureSpreadCanMoveBeforeUnderTrickRoom() {
        // The owner's screenshot spread runs 31 Speed: dropping it moves Mega Meganium before Rillaboom and others under Trick Room.
        val goals = spreadGoals(b, ImproveOwnerTeamTest.ownerTeam, 0, 20)
        val reach = goals.filter { it.goal is SpreadGoal.Outspeed && it.state == GoalState.REACH }
        assertTrue(reach.map { it.chip }.toString(), reach.any { it.chip == "Rillaboom" })
        val made = makeSpread(b, ImproveOwnerTeamTest.ownerTeam, 0, listOf(reach.first().goal))!!
        assertTrue(made.results.single().met)
        assertEquals(0, made.sp.spe)
    }

    @Test fun topNChangesTheList() {
        val ten = spreadGoals(b, team, 0, 10)
        val thirty = spreadGoals(b, team, 0, 30)
        assertTrue("${ten.size} vs ${thirty.size}", thirty.size > ten.size)
        assertTrue(ten.map { it.goal.threatId }.toSet().size <= 10)
    }

    @Test fun aMetGoalStaysMetInTheMadeSpread() {
        val goals = spreadGoals(b, team, 0, 20)
        val pick = listOfNotNull(
            goals.firstOrNull { it.goal is SpreadGoal.Survive && it.state == GoalState.REACH }?.goal,
            goals.firstOrNull { it.goal is SpreadGoal.Outspeed && it.state == GoalState.MET }?.goal,
            goals.firstOrNull { it.goal is SpreadGoal.Ko && it.state == GoalState.MET }?.goal,
        )
        assertEquals(3, pick.size)
        val made = makeSpread(b, team, 0, pick)!!
        made.results.forEach { assertTrue(it.text, it.met) }
        assertTrue(made.spare in 0..b.data.rules.maxSpTotal)
        // Every point placed, said once: what the goals need and where the rest went; never "SP left" beside a full spread.
        assertEquals(b.data.rules.maxSpTotal, made.sp.total)
        val line = app.pokihelp.feature.teams.page.madeSpreadLine(made)
        assertTrue(line, line.startsWith("3 of 3 goals met · Goals need ") && "SP left" !in line)
        if (made.spare > 0) assertTrue(line, "the other ${made.spare} SP go to" in line)
    }
}
