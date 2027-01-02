package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Results spec R1: the top foes, worst first, read as the Meta threats part reads them. */
class WorstMatchupsTest {
    private val brain get() = MetaBrainFixture.brain
    private val teams = listOf(
        MetaBrainFixture.usualTeam("arcanine", "garchomp", "incineroar", "farigiraf", "archaludon", "kingambit"),
        MetaBrainFixture.usualTeam("clawitzer", "grimmsnarl", "heatran", "primarina", "whimsicott", "sneasler"),
        MetaBrainFixture.usualTeam("garchomp", "incineroar", "milotic"),
    )

    /** The points the Meta threats part takes per foe id. */
    private fun lost(slots: List<TeamSlot>): Map<String, Double> = brain.estimate(slots).parts.first { it.part == Part.THREATS }.reasons
        .filter { it.key.startsWith("threat:") }.associate { it.key.split(':')[1] to -it.points }

    @Test
    fun theFirstFoeCostsTheThreatsPartMost() = teams.forEach { team ->
        val worst = worstMatchups(brain, team)
        val lost = lost(team)
        val max = brain.scorer.max(Part.THREATS)
        assertEquals(lost.values.max(), lost.getValue(worst.first().foe.id), 1e-9)
        worst.forEach { assertEquals(it.foe.id, lost.getValue(it.foe.id), it.trouble * max, 1e-9) }
    }

    @Test
    fun everyFoeOnceWorstFirstTiesByRank() = teams.forEach { team ->
        val worst = worstMatchups(brain, team)
        assertEquals((1..brain.threats.size).toList(), worst.map { it.rank }.sorted())
        worst.zipWithNext { a, b -> assertTrue(a.trouble > b.trouble || a.trouble == b.trouble && a.rank < b.rank) }
        worst.forEach { m ->
            assertTrue(m.trouble >= 0.0)
            assertTrue(m.beatenBy.none { it in m.losesTo })
        }
    }

    @Test
    fun emptySlotsAndAnEmptyTeamAreFine() {
        assertEquals(emptyList<FoeMatchup>(), worstMatchups(brain, emptyList()))
        assertEquals(emptyList<FoeMatchup>(), worstMatchups(brain, List(TEAM_SIZE) { TeamSlot() }))
        val three = teams[2]
        assertEquals(worstMatchups(brain, three), worstMatchups(brain, listOf(TeamSlot()) + three + TeamSlot()))
    }

    // --- One fix for a matchup -----------------------------------------------------------------------------------------------------

    private val owner get() = OptimizeFixtures.ownerTeam
    private fun tournament(n: Int): List<TeamSlot> = MetaBrainFixture.brain.context.metaTeams.filter { t -> t.slots.count { it.speciesId != null } == TEAM_SIZE }[n].slots

    /** Every rule a fix must keep, whatever the team. */
    private fun check(team: List<TeamSlot>, m: FoeMatchup, f: MatchupFix) {
        val next = applyChanges(team, listOf(f.change))
        val label = "${m.foe.name}: ${f.line}"
        assertEquals("$label is one slot", 1, next.indices.count { next[it] != team[it] })
        assertTrue("$label costs points", f.after >= f.before)
        assertEquals("$label: before is the shown score", brain.score(team).total, f.before, 1e-6)
        assertEquals("$label: after is the shown score", brain.score(next).total, f.after, 1e-6)
        assertTrue("$label: another member beats it", worstMatchups(brain, next).first { it.foe.id == m.foe.id }.beatenBy.size > m.beatenBy.size)
        assertTrue(label, noNewProblem(BrainFixtures.data, team[f.change.slot], next[f.change.slot]))
        assertEquals("$label: a job is lost", null, jobBreak(team, f.change.slot, next[f.change.slot], brain::member))
        assertEquals(label, null, improveClash(BrainFixtures.data, next, team))
        // A faster Pokémon that priority beats to the hit does not "move second" by Speed.
        Regex("""moves second: Speed (\d+) vs (\d+)\)""").find(f.costs.orEmpty())?.destructured?.let { (mine, theirs) -> assertTrue("$label: ${f.costs}", mine.toInt() < theirs.toInt()) }
    }

    @Test
    fun aFixAnswersTheFoeAndKeepsTheTeamsRules() {
        var found = 0
        for ((name, team) in listOf("Owner" to owner, "Tournament 1" to tournament(0), "Tournament 2" to tournament(4), "Tournament 3" to tournament(9))) {
            println("FIX == $name: ${team.map { it.speciesId }} ${"%.1f".format(brain.score(team).total)}")
            for (m in worstMatchups(brain, team).filter { it.trouble > 0 }.take(6)) {
                val t0 = System.nanoTime()
                val f = fixFor(brain, team, m)
                println("FIX ${m.foe.name} #${m.rank} (${m.beatenBy.size} beat it, ${m.losesTo.size} lose): ${f?.let { "${it.line} | ${it.fixes} | ${it.costs?.replace("\n", " / ")} | ${"%.1f → %.1f".format(it.before, it.after)}" } ?: "none"} [${(System.nanoTime() - t0) / 1_000_000} ms]")
                if (f != null) { found++; check(team, m, f) }
            }
        }
        assertTrue("some matchup has a fix", found > 0)
    }

    @Test
    fun theOnlyMegaAndTheMainSameTypeAttackStay() {
        for (team in listOf(owner, tournament(0), tournament(4), tournament(9))) {
            println("SETS " + team.joinToString(" | ") { "${it.speciesId} @${it.item}: ${it.moves}" })
            val had = brain.membersOf(team).count { it.isMega }
            for (m in worstMatchups(brain, team)) {
                val f = fixFor(brain, team, m) ?: continue
                val next = applyChanges(team, listOf(f.change))
                val i = f.change.slot
                if (had > 0) assertTrue(f.line, brain.membersOf(next).any { it.isMega })
                assertEquals(f.line, null, coreLoss(brain.member(team[i])!!, brain.member(next[i])!!, brain.membersOf(team - team[i])))
            }
        }
    }

    @Test
    fun coreLossNamesTheMegaAndTheAttack() {
        val glide = tournament(9).first { it.speciesId == "rillaboom" }.copy(moves = listOf("woodhammer", "fakeout", "uturn", "protect"))
        val one = brain.member(glide)!!
        assertEquals("Wood Hammer goes, no other Grass attack stays", coreLoss(one, brain.member(glide.copy(moves = listOf("highhorsepower", "fakeout", "uturn", "protect")))!!, emptyList()))
        assertEquals(null, coreLoss(one, brain.member(glide.copy(moves = listOf("grassyglide", "fakeout", "uturn", "protect")))!!, emptyList()))
        val mega = brain.membersOf(owner).first { it.isMega }
        assertEquals("${mega.name} is your only Mega", coreLoss(mega, one, listOf(one)))
        assertEquals(null, coreLoss(mega, one, listOf(mega)))
    }

    /** A search cut short says so and gives the full answer when it goes on. */
    @Test
    fun keepLookingCarriesOn() {
        val m = worstMatchups(brain, owner).first { it.foe.name == "Rillaboom" }
        val search = FixSearch(brain, owner)
        var late = false
        assertEquals(null, search.fix(m, budgetMs = 1, onTimeOut = { late = true }))
        assertTrue(late)
        assertEquals(FixSearch(brain, owner).fix(m, budgetMs = 120_000)?.line, search.fix(m, budgetMs = 120_000)?.line) // no clock: both look at everything
    }

    /** "Next fix" leaves out the changes it has shown: every answer is a new one, none better than the one before. */
    @Test
    fun theNextFixIsAnother() {
        // The owner team's only fixes were items nobody holds (0.78.0), so a tournament team.
        val team = tournament(0)
        val m = worstMatchups(brain, team).first { fixFor(brain, team, it) != null }
        val search = FixSearch(brain, team)
        val seen = mutableListOf<MatchupFix>()
        while (seen.size < 3) seen += search.fix(m, skip = seen.mapTo(HashSet()) { it.change.key }) ?: break
        assertEquals(fixFor(brain, team, m)?.line, seen.first().line)
        assertEquals(seen.size, seen.map { it.change.key }.toSet().size)
    }

    /** A good newcomer comes with an item players hold on it; an odd one used to cost it its place (0.78.0). */
    @Test
    fun aNewcomerHoldsAUsualItem() {
        val b = MetaBrainFixture.brain
        val team = tournament(4)
        val swaps = worstMatchups(b, team).filter { it.trouble > 0 }.take(3).mapNotNull { fixFor(b, team, it)?.change }.filter { it.kind == ChangeKind.SWAP }
        assertTrue(swaps.isNotEmpty())
        for (c in swaps) assertFalse("${c.to}", oddItem(b, applyChanges(team, listOf(c)), c.slot))
    }

    /** "Fixes Sylveon too" names only foes nobody beat before and somebody beats after. */
    @Test
    fun fixesTooNamesFoesNobodyBeatBefore() {
        for (m in worstMatchups(brain, owner).filter { it.trouble > 0 }.take(4)) {
            val f = fixFor(brain, owner, m) ?: continue
            val before = worstMatchups(brain, owner).filter { it.beatenBy.isEmpty() }.map { it.foe.name }
            val after = worstMatchups(brain, applyChanges(owner, listOf(f.change))).filter { it.beatenBy.isNotEmpty() }.map { it.foe.name }
            val too = fixesToo(brain, owner, f.change, m)
            assertEquals((before.toSet() intersect after.toSet()) - m.foe.name, too.toSet())
        }
    }

    @Test
    fun aLockedMemberAndKeptMovesStay() {
        val team = owner.mapIndexed { i, s -> if (i == 0) s.copy(keep = setOf(0, 1, 2, 3)) else s }
        val locked = setOf(1, 2, 3)
        for (m in worstMatchups(brain, team).filter { it.trouble > 0 }.take(4)) {
            val f = fixFor(brain, team, m, locked = locked) ?: continue
            assertTrue(f.line, f.change.slot !in locked)
            if (f.change.slot == 0) assertEquals(team[0].moves, f.change.apply(team[0]).moves)
        }
        assertEquals("nobody may change", null, worstMatchups(brain, team).first().let { fixFor(brain, team, it, locked = team.indices.toSet()) })
    }

    @Test
    fun aTeamWithEmptySlotsHasFixesToo() {
        val team = listOf(TeamSlot()) + teams[2]
        worstMatchups(brain, team).filter { it.trouble > 0 }.take(3).forEach { m -> fixFor(brain, team, m)?.let { f -> assertTrue(team[f.change.slot].speciesId != null) } }
        val some = worstMatchups(brain, team).first()
        assertEquals(null, fixFor(brain, List(TEAM_SIZE) { TeamSlot() }, some))
    }

    @Test
    fun cancellingEndsTheSearch() {
        val m = worstMatchups(brain, owner).first()
        assertThrows(java.util.concurrent.CancellationException::class.java) { fixFor(brain, owner, m, checkCancel = { throw java.util.concurrent.CancellationException() }) }
    }
}
