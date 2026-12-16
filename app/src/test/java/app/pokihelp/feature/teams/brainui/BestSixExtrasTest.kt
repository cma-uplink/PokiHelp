package app.pokihelp.feature.teams.brainui

import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.TeamJob
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules, strong pairs, rule problems and what to get next. */
class BestSixExtrasTest {
    private val data = RealData.data
    private val roster = teamRoster(data)

    @Test fun rulesAreKeptAndStayConsistent() {
        val r = BestSixRules().withMust("torkoal").withMust("venusaur").withNever("garchomp").toggled(TeamJob.FAKE_OUT)
        assertEquals(r, BestSixRules.of(r.saved()))
        assertEquals(BestSixRules(), BestSixRules.of(null))
        assertEquals(BestSixRules(), BestSixRules.of("rubbish"))
        assertEquals(listOf("torkoal"), r.withNever("venusaur").must) // never takes it off must
        assertTrue("venusaur" !in r.withNever("venusaur").withMust("venusaur").never)
        val full = (1..6).fold(BestSixRules()) { acc, i -> acc.withMust("p$i") }
        assertEquals(MAX_MUST, full.must.size) // a sixth is refused
        assertEquals(listOf(TeamJob.FAKE_OUT), r.toggled(TeamJob.PIVOT).toggled(TeamJob.PIVOT).jobs.toList())
        assertTrue(TeamJob.SETTER !in ruleJobs(TeamPlan.OVERALL))
        assertTrue(TeamJob.SETTER in ruleJobs(TeamPlan.SUN))
    }

    @Test fun pairsComeFromRulesAndOneAwayNamesTheMissingHalf() {
        val box = setOf("torkoal", "venusaur", "indeedeef", "farigiraf", "garchomp", "talonflame")
        val pairs = strongPairs(data, roster, box)
        val owned = pairs.filter { it.missing == null }
        // Drought and Chlorophyll; Follow Me beside Trick Room; Earthquake beside a Flying type.
        assertTrue(owned.joinToString { it.text }, owned.any { it.a == "torkoal" && it.b == "venusaur" && "Chlorophyll" in it.text && "Drought" in it.text })
        assertTrue(owned.joinToString { it.text }, owned.any { it.b == "indeedeef" && "Follow Me" in it.text })
        assertTrue(owned.joinToString { it.text }, owned.any { it.a == "garchomp" && it.b == "talonflame" && "Earthquake" in it.text })
        owned.forEach { assertTrue(it.a in box && it.b in box) }
        val away = pairs.filter { it.missing != null }
        assertTrue(away.size in 1..3)
        away.forEach { assertTrue(it.missing !in box && (it.a in box || it.b in box)) }
        assertEquals(pairs, strongPairs(data, roster, box)) // same order every time
        // Garchomp alone with nothing to pair: no owned pair, only one-away ones.
        assertTrue(strongPairs(data, roster, setOf("garchomp")).all { it.missing != null })
    }

    @Test fun aRuleThatCannotBeMetIsNamedWithItsChange() {
        val brain = BrainFixtures.fresh(owned = listOf("snorlax", "garchomp", "kingambit", "gholdengo", "torkoal", "milotic").map { OwnedEntry(it) })
        val team = brain.bestSix(BestSixOptions(requiredJobs = setOf(TeamJob.REDIRECTION), budgetMs = 30_000))
        val lines = ruleProblems(BestSixRules(jobs = setOf(TeamJob.REDIRECTION)), team, ownedOnly = true) { data.speciesById[it]?.name ?: it }
        assertEquals(lines.toString(), 1, lines.size)
        assertTrue(lines[0], "redirection" in lines[0] && "Only my Pokémon" in lines[0])
        assertTrue(ruleProblems(BestSixRules(), team, true) { it }.isEmpty())
    }

    @Test fun nextPicksAreNotOwnedRealGainsEachOnce() {
        val box = listOf("snorlax", "garchomp", "kingambit", "gholdengo", "torkoal", "milotic").map { OwnedEntry(it) }
        val brain = BrainFixtures.fresh(owned = box)
        val team = brain.bestSix(BestSixOptions(budgetMs = 30_000))
        val picks = nextPicks(brain, team)
        assertTrue(picks.size in 1..3)
        assertEquals(picks.size, picks.map { it.speciesId }.distinct().size)
        picks.forEach { p ->
            assertTrue(p.speciesId !in box.map { it.speciesId })
            assertTrue(p.gain > 0)
            assertTrue(p.inPlaceOf in team.slots.map { it.speciesId })
        }
        assertEquals(picks.sortedByDescending { it.gain }, picks)
        assertTrue(nextPickLine(picks[0]) { it }.startsWith("In place of "))
    }

    @Test fun threeTeamsAtLeastTwoApartAndTheirGlance() {
        val brain = BrainFixtures.fresh(owned = listOf("charizard", "venusaur", "torkoal", "whimsicott", "incineroar", "garchomp", "kingambit", "gholdengo", "dragonite", "milotic", "sneasler", "rillaboom").map { OwnedEntry(it) })
        val best = brain.bestSix(BestSixOptions(plan = TeamPlan.SUN, teams = RESULT_TEAMS, budgetMs = 60_000))
        val teams = teamsOf(best)
        assertEquals(3, teams.size)
        for (i in teams.indices) for (j in teams.indices) if (i < j) {
            val shared = teams[i].slots.mapNotNull { it.speciesId }.intersect(teams[j].slots.mapNotNull { it.speciesId }.toSet())
            assertTrue("teams $i and $j share $shared", shared.size <= 4)
        }
        val g = glance(data, teams[0])
        assertEquals(6, g.species.size)
        assertTrue(g.grade.isNotEmpty())
        assertEquals(3, glanceColumns(411f, 1f))
        assertEquals(1, glanceColumns(320f, 1.3f))
        assertEquals(1, glanceColumns(360f, 1.3f))
    }
}
