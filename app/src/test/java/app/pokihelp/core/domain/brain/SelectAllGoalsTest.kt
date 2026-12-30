package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.pro.prep.SET_STYLES
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.styleSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Select all" (any number of goals) and the one-tap styles (owner 2026-12-29), on the live top 50. */
class SelectAllGoalsTest {
    private val b = MetaBrainFixture.brain
    private val team = ImproveOwnerTeamTest.ownerTeam
    private fun legal(sp: Stats) = sp.total <= b.data.rules.maxSpTotal && Stat.entries.all { sp[it] in 0..b.data.rules.maxSpPerStat }

    @Test fun manyGoalsMeetAtLeastAsManyAsAnyOneStatDoes() {
        for (i in team.indices) for (kind in listOf(SpreadGoal.Ko::class, SpreadGoal.Survive::class, SpreadGoal.Outspeed::class, null)) {
            val goals = spreadGoals(b, team, i, 50).map { it.goal }.filter { kind == null || kind.isInstance(it) }
            if (goals.size <= 3) continue
            val at = System.nanoTime()
            val made = makeSpread(b, team, i, goals)!!
            val ms = (System.nanoTime() - at) / 1_000_000
            println("slot $i ${kind?.simpleName ?: "all"}: ${made.results.count { it.met }} of ${goals.size} · ${made.sp} · $ms ms")
            assertTrue(legal(made.sp)); assertTrue(legal(made.need))
            assertEquals(goals, made.results.map { it.goal })
            // No worse than the spread it has, nor than every goal met on its own points alone.
            val now = makeSpreadCount(goals, i)
            assertTrue("slot $i $kind: ${made.results.count { it.met }} < $now", made.results.count { it.met } >= now)
        }
    }

    /** How many of [goals] the spread the slot has meets, asked goal by goal of the goal list itself. */
    private fun makeSpreadCount(goals: List<SpreadGoal>, i: Int): Int =
        spreadGoals(b, team, i, 50).count { it.state == GoalState.MET && it.goal in goals }

    @Test fun fourGoalsGiveTheSameCountAsTryingEverySet() {
        // Three goals go through every subset; the same three with one more that is met anyway must keep them.
        val all = spreadGoals(b, team, 0, 20)
        val three = listOf(SpreadGoal.Survive::class, SpreadGoal.Outspeed::class, SpreadGoal.Ko::class).mapNotNull { k -> all.firstOrNull { k.isInstance(it.goal) && it.state != GoalState.NO }?.goal }
        val few = makeSpread(b, team, 0, three)!!.results.count { it.met }
        val more = makeSpread(b, team, 0, three + all.first { it.goal !in three && it.state != GoalState.NO }.goal)!!.results.count { it.met }
        assertTrue("$more < $few", more >= few)
    }

    @Test fun stylesKeepTheItemAndLockedMovesAndNeverDoWorseOnTheirOwnCount() {
        for (i in team.indices) for (role in SET_STYLES) for (keep in listOf(true, false)) {
            val locked = team.toMutableList().also { it[i] = it[i].copy(keep = setOf(1)) }
            val at = System.nanoTime()
            val s = styleSet(b, locked, i, role, keep, 50)
            assertNotNull(s); s!!
            println("slot $i $role keep=$keep: KO ${s.before.beaten}→${s.after.beaten}, OHKO ${s.before.ohko}→${s.after.ohko}, safe ${s.before.notOhkod}→${s.after.notOhkod} · ${s.after.nature} ${s.after.sp} · ${s.slot.moves} · ${(System.nanoTime() - at) / 1_000_000} ms")
            assertEquals(locked[i].item, s.slot.item)
            assertEquals(locked[i].moves[1], s.slot.moves[1])
            assertEquals(4, s.slot.moves.filterNotNull().distinct().size)
            if (keep) assertEquals(locked[i].moves, s.slot.moves)
            assertTrue(legal(s.slot.sp))
            if (role == SpreadRole.DEFENSIVE) assertTrue(s.after.notOhkod >= s.before.notOhkod)
            if (role == SpreadRole.OFFENSE) assertTrue(s.after.firsts >= s.before.firsts)
        }
    }

    @Test fun aLockedNatureStays() {
        val locked = team.toMutableList().also { it[0] = it[0].copy(locks = it[0].locks.copy(nature = true)) }
        SET_STYLES.forEach { assertEquals(locked[0].nature, styleSet(b, locked, 0, it, false, 20)!!.slot.nature) }
    }
}
