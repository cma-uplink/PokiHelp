package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.reviewTeam1
import app.pokihelp.core.domain.brain.BrainFixtures.six
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Improve team (Wisp ideas spec 5, review focus 4): a time-boxed hill-climb that never touches what the user holds fixed. */
class TeamImproverTest {
    private val brain = BrainFixtures.brain()

    private fun run(slots: List<TeamSlot>, locked: Set<Int> = emptySet(), anchor: String? = null, budgetMs: Long = 3000) =
        improveTeam(brain, slots, locked, anchor, budgetMs) {}

    /** The team with every change applied, and what that team should look like by the rules. */
    private fun assertFair(slots: List<TeamSlot>) {
        assertNull(slots.toString(), improveClash(data, slots))
        val nums = slots.mapNotNull { it.speciesId }.map { data.speciesById.getValue(it).num }
        assertEquals(nums.distinct(), nums)
        val items = slots.mapNotNull { it.item }
        assertEquals(items.distinct(), items)
    }

    @Test fun lockedSlotsNeverChange() {
        val locked = setOf(0, 2, 4)
        val result = run(reviewTeam1, locked)
        assertTrue(result.changes.none { it.slot in locked })
        val after = applyChanges(reviewTeam1, result.changes)
        locked.forEach { assertEquals(reviewTeam1[it], after[it]) }
        assertFair(after)
    }

    @Test fun keptMovesNeverChangeAndAKeptSlotIsNeverSwapped() {
        val team = reviewTeam1.mapIndexed { i, s -> if (i == 3) s.copy(keep = setOf(0, 1)) else s }
        val result = run(team)
        assertTrue(result.changes.none { it.slot == 3 && it.kind in setOf(ChangeKind.SWAP, ChangeKind.ADD) })
        val after = applyChanges(team, result.changes)
        assertEquals(team[3].speciesId, after[3].speciesId)
        assertEquals(team[3].moves.take(2), after[3].moves.take(2))
        assertEquals(setOf(0, 1), after[3].keep)
    }

    @Test fun theAnchorNeverChanges() {
        val result = run(reviewTeam1, anchor = "garchomp")
        assertTrue(result.changes.none { it.slot == 1 })
        assertEquals(reviewTeam1[1], applyChanges(reviewTeam1, result.changes)[1])
        // A Mega form anchor maps to its team species.
        val zard = six(mon("charizard", "heatwave", "airslash", "protect", item = "charizarditey"), mon("incineroar", "fakeout", "flareblitz"))
        val megaRun = run(zard, anchor = "charizardmegay")
        assertTrue(megaRun.changes.none { it.slot == 0 })
    }

    @Test fun theResultNeverScoresLowerAndMatchesTheAppliedTeam() {
        val result = run(reviewTeam1)
        assertEquals(brain.score(reviewTeam1).total, result.before, 1e-9)
        assertTrue("${result.before} -> ${result.after}", result.after >= result.before)
        val after = applyChanges(reviewTeam1, result.changes)
        assertEquals(result.after, brain.score(after).total, 1e-6)
        assertFair(after)
        if (result.changes.isNotEmpty()) assertTrue(result.after > result.before)
        assertTrue(result.changes.all { it.reason.isNotBlank() && it.from.isNotBlank() && it.to.isNotBlank() && it.who.isNotBlank() })
    }

    /** The review team spends no Stat Points and leaves Talonflame without an item: there is something to gain. */
    @Test fun aTeamWithGapsGetsBetter() {
        val result = run(reviewTeam1)
        result.changes.forEach { println("${it.kind} ${it.who}: ${it.from} -> ${it.to} | ${it.reason}") }
        println("score ${result.before} -> ${result.after}, timed out ${result.timedOut}")
        assertTrue(result.changes.isNotEmpty())
        assertTrue(result.after > result.before)
    }

    @Test fun nothingToImproveGivesNoChanges() {
        val all = run(reviewTeam1, locked = (0 until 6).toSet())
        assertTrue(all.changes.isEmpty())
        assertEquals(all.before, all.after, 0.0)
        val empty = run(List(6) { TeamSlot() }, locked = (0 until 6).toSet())
        assertTrue(empty.changes.isEmpty())
    }

    @Test fun aShortTeamIsFilledAroundItsLockedMembers() {
        val team = six(mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", item = "sitrusberry", ability = "intimidate"), mon("garchomp", "earthquake", "dragonclaw"))
        val result = run(team, locked = setOf(0))
        val after = applyChanges(team, result.changes)
        assertEquals(team[0], after[0])
        assertTrue(result.after >= result.before)
        assertFair(after)
        assertTrue(after.count { s -> brain.member(s)?.isMega == true } <= 1)
    }

    @Test fun theBudgetIsRespected() {
        val start = System.nanoTime()
        val result = run(reviewTeam1, budgetMs = 100)
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("took $ms ms", ms < 100 + 2500)
        assertTrue(result.after >= result.before)
        assertFair(applyChanges(reviewTeam1, result.changes))
    }

    @Test fun cancellingStopsTheSearch() {
        class Stop : RuntimeException()
        try {
            improveTeam(brain, reviewTeam1, emptySet(), null, 3000) { throw Stop() }
            fail("checkCancel's exception must end the run")
        } catch (_: Stop) {
        }
    }

    @Test fun clashesNameTheRuleTheyBreak() {
        val a = mon("incineroar", "fakeout", item = "sitrusberry")
        val b = mon("garchomp", "earthquake", item = "sitrusberry")
        assertEquals("Two Pokémon would hold Sitrus Berry", improveClash(data, six(a, b)))
        assertEquals("Two Pokémon would be the same species", improveClash(data, six(a, a.copy(item = null))))
        val zard = mon("charizard", "heatwave", item = "charizarditey")
        val chomp = mon("garchomp", "earthquake", item = "garchompite")
        assertEquals("Only one Pokémon can Mega Evolve", improveClash(data, six(zard, chomp)))
        assertNull(improveClash(data, reviewTeam1))
        // A team imported with a clash may keep it; only a new one counts.
        assertNull(improveClash(data, six(a, b), base = six(a, b)))
        assertEquals("Two Pokémon would hold Sitrus Berry", improveClash(data, six(a, b), base = six(a, b.copy(item = null))))
    }

    @Test fun applyingSomeChangesKeepsTheRestOfTheSlot() {
        val slot = reviewTeam1[0]
        val item = Change(0, ChangeKind.ITEM, "Incineroar", "Sitrus Berry", "Leftovers", "x") { it.copy(item = "leftovers") }
        val after = applyChanges(reviewTeam1, listOf(item))
        assertEquals(slot.copy(item = "leftovers"), after[0])
        assertEquals(reviewTeam1.drop(1), after.drop(1))
        assertEquals(reviewTeam1, applyChanges(reviewTeam1, emptyList()))
    }
}
