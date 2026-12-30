package app.pokihelp.feature.teams.page

import app.pokihelp.boards.SlotFixtures
import app.pokihelp.boards.TeamFixtures
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.SpeedMode
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Make spread" (T19): the goal rows, the words of the result, and the answers to its two questions. */
class SpreadGoalLogicTest {
    private val b = MetaBrainFixture.brain
    private val survive = SpreadGoal.Survive("garchomp", "dragonclaw")
    private val before = SpreadGoal.Outspeed("charizardmegay", SpeedMode.PLAIN)
    private val back = SpreadGoal.LiveThenKo("rillaboom", "woodhammer", "earthquake", true)
    private val two = SpreadGoal.TwoHits("kingambit", "kowtowcleave", "charizardmegay", "heatwave")
    private val ko = SpreadGoal.Ko("kingambit", "earthquake", 2)
    private val names = mapOf("garchomp" to "Garchomp", "charizardmegay" to "Mega Charizard Y", "rillaboom" to "Rillaboom", "kingambit" to "Kingambit")
    private val moves = mapOf("dragonclaw" to "Dragon Claw", "woodhammer" to "Wood Hammer", "earthquake" to "Earthquake", "kowtowcleave" to "Kowtow Cleave", "heatwave" to "Heat Wave")
    private fun line(g: SpreadGoal) = goalLine(g, names::getValue, moves::getValue)

    @Test fun everyGoalComesBackFromSavedState() {
        val all = listOf(survive, before, before.copy(mode = SpeedMode.TRICK_ROOM), back, back.copy(foeFirst = false), two, ko)
        assertEquals(all, all.map { goalOf(goalKey(it)) })
        assertNull(goalOf("")); assertNull(goalOf("survive|garchomp")); assertNull(goalOf("before|garchomp|SOON")); assertNull(goalOf("ko|a|b|x"))
    }

    @Test fun aRowNamesItsOnePokemonOrCountsItsGoals() {
        assertNull(goalRowValue(GoalRow.SURVIVE, listOf(before), names::getValue))
        assertEquals("Garchomp", goalRowValue(GoalRow.SURVIVE, listOf(survive, before), names::getValue))
        assertEquals("2 goals", goalRowValue(GoalRow.SURVIVE, listOf(survive, two), names::getValue)) // two hits in one turn are hits to survive
        assertEquals("Rillaboom", goalRowValue(GoalRow.HIT_BACK, listOf(back), names::getValue))
    }

    @Test fun goalsGoInAndOutWithoutALimit() {
        assertEquals(listOf(survive), toggleGoal(emptyList(), survive))
        assertEquals(emptyList<SpreadGoal>(), toggleGoal(listOf(survive), survive))
        val three = listOf(survive, before, back)
        assertEquals(three + two, toggleGoal(three, two))
        assertEquals(listOf(survive, back), toggleGoal(three, before))
    }

    @Test fun selectAllKeepsWhatWasPickedFirstAndClearsOnlyItsOwnList() {
        assertEquals(listOf(before, survive, two), toggleAll(listOf(before, survive), listOf(survive, two)))
        assertEquals(listOf(before), toggleAll(listOf(before, survive, two), listOf(survive, two)))
    }

    @Test fun aLongResultHasOneLinePerKind() {
        val made = app.pokihelp.core.domain.brain.MadeSpread(app.pokihelp.core.data.Stats.ZERO, listOf(
            app.pokihelp.core.domain.brain.GoalResult(ko, true, ""), app.pokihelp.core.domain.brain.GoalResult(SpreadGoal.Ko("garchomp", "earthquake", 1), false, ""),
            app.pokihelp.core.domain.brain.GoalResult(survive, true, ""),
        ), "")
        assertEquals(listOf(GoalKindLine("Survives 1 of 1", null, true), GoalKindLine("KOs 1 of 2 (OHKO 0)", "Not Garchomp", false)), goalKindLines(made, names::getValue))
        assertEquals("Not A, B, C, D +2", namesLine("Not", listOf("A", "B", "C", "D", "E", "F")))
    }

    @Test fun theResultLinesUseTheBoardsWords() {
        assertEquals("Survives Garchomp’s Dragon Claw", line(survive))
        assertEquals("Moves before Mega Charizard Y", line(before))
        assertEquals("Moves before Mega Charizard Y under Trick Room", line(before.copy(mode = SpeedMode.TRICK_ROOM)))
        assertEquals("Lives Rillaboom’s Wood Hammer, then OHKOs back", line(back))
        assertEquals("Moves first and OHKOs Rillaboom with Earthquake", line(back.copy(foeFirst = false)))
        assertEquals("2HKOs Kingambit with Earthquake", line(ko))
    }

    private val slots = SlotFixtures.team(SlotFixtures.garchomp.copy(item = "lifeorb"))
    private val brain = TeamFixtures.brain
    private val foes by lazy { spreadFoes(brain, spreadGoals(brain, slots, 3, 20), 20) }

    @Test fun aQuestionsAnswerAgreesWithTheSpreadMaker() {
        assertTrue(foes.size > 10)
        for (f in foes) {
            val a = hitBackAnswer(brain, slots, 3, f, "earthquake")!!
            val made = makeSpread(brain, slots, 3, listOf(a.goal))!!
            assertEquals("${f.name}: ${a.badge}", a.tone != StatusTone.BAD, made.results.single().met)
            assertTrue(a.line, a.line.endsWith("%"))
        }
    }

    @Test fun twoHitsAddUpAndAPartnersIntimidateSaysItIsNotCounted() {
        val (one, second) = foes[0] to foes[1]
        val plain = twoHitAnswer(brain, slots, 3, one, second, intimidate = false, tailwind = false)!!
        assertTrue(plain.line, plain.line.startsWith("Takes ") && plain.line.endsWith("% from both together"))
        assertNull(plain.note)
        val helped = twoHitAnswer(brain, slots, 3, one, second, intimidate = true, tailwind = true)!!
        assertTrue(helped.note!!, helped.note!!.startsWith("With Tailwind it moves before ") && helped.note!!.endsWith("The goal is counted without a partner’s Intimidate."))
        assertEquals(plain.goal, helped.goal)
    }

    @Test fun theListPutsPickedGoalsFirstThenTheMostUsed() {
        val options = spreadGoals(brain, slots, 3, 20).filter { goalRow(it.goal) == GoalRow.SURVIVE }
        val order = foes.map { it.id }
        val picked = options.first { it.goal.threatId == order[5] }.goal
        val list = goalList(options, order, listOf(picked))
        assertEquals(picked, list.first().goal)
        assertEquals(order.filter { it != order[5] }, list.drop(1).map { it.goal.threatId }.filter { it in order })
    }
}
