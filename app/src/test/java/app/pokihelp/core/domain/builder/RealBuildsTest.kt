package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.COMMANDER
import app.pokihelp.core.domain.brain.DONDOZO
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.LiveBrainFixture
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.oddItem
import app.pokihelp.core.domain.brain.oddMove
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The check before every release (owner 2027-01-02) for teams built around a Pokémon and for the picks of an empty place, beside [RealTeamsTest]. */
class RealBuildsTest {
    private val b = brain
    private val empty = List(TEAM_SIZE) { TeamSlot() }
    private fun around(id: String) = built.getOrPut(id) { DefaultTeamBuilder(b).finish(BuilderRequest(BuilderTask.AROUND, empty, id)) }
    private fun full() = b.context.metaTeams.map { it.slots }.filter { t -> t.size == TEAM_SIZE && t.all { it.speciesId != null && it.moves.size == 4 } }
    private fun without(t: List<TeamSlot>, i: Int) = t.toMutableList().also { it[i] = TeamSlot() }
    private fun BuilderChoice.all() = listOfNotNull(best) + alsoGood

    @Test fun aPokemonPlayersBringAsItsMegaIsBuiltThatWay() {
        for (id in listOf("charizard", "metagross", "gardevoir")) {
            val stones = data.species.filter { it.isMega && it.baseSpecies == id }.mapNotNull { it.megaItem }
            val held = b.context.played.filter { it.speciesId == id }.map { it.item }
            assertTrue("$id ${b.usualMega(id)}", b.usualMega(id) in stones)
            if (held.size >= 8) assertEquals(id, held.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key, b.usualMega(id))
        }
        val teams = around("charizard").teams
        assertTrue(teams.isNotEmpty())
        for (t in teams) assertEquals(listOf("charizard"), t.slots.filter { battleSpecies(data, it)?.isMega == true }.map { it.speciesId })
        // Both ways are played, and Sylveon has no Mega.
        assertNull(b.usualMega("garchomp"))
        assertNull(b.usualMega("sylveon"))
    }

    @Test fun anotherMegaOnTheTeamOrABegunSetDecides() {
        val dragon = MetaBrainFixture.usualTeam("dragonite")[0].copy(item = "dragoninite")
        val beside = withMain(b, BuilderRequest(BuilderTask.AROUND, listOf(dragon) + List(5) { TeamSlot() }, "charizard"))
        assertTrue(beside.first { it.speciesId == "charizard" }.item !in b.megaStones)
        val begun = withMain(b, BuilderRequest(BuilderTask.AROUND, listOf(TeamSlot("charizard", item = "lifeorb")) + List(5) { TeamSlot() }, "charizard"))
        assertEquals("lifeorb", begun[0].item)
    }

    @Test fun theMostPointsComeFirst() {
        for ((k, t) in full().take(6).withIndex()) {
            val c = DefaultTeamBuilder(b).choose(BuilderRequest(BuilderTask.AROUND, without(t, k % TEAM_SIZE)), k % TEAM_SIZE)
            val gains = c.all().map { oneDecimal(it.gain).toDouble() }
            assertEquals("$k ${c.all().map { it.speciesId }}", gains.sortedDescending(), gains)
            for (p in c.all()) if (battleSpecies(data, p.set)?.isMega != true) assertNull("$k ${p.speciesId} without its stone", b.usualMega(p.speciesId))
        }
    }

    @Test fun theMissingHalfOfACommanderPairComesFirst() {
        val rest = MetaBrainFixture.usualTeam("rillaboom", "sneasler", "incineroar", "garchomp")
        val fish = MetaBrainFixture.usualTeam("tatsugiri")[0].copy(ability = COMMANDER)
        val c = DefaultTeamBuilder(b).choose(BuilderRequest(BuilderTask.AROUND, rest + fish + TeamSlot()), 5)
        assertEquals(DONDOZO, c.best?.speciesId)
        assertTrue(c.best!!.good.first().text.startsWith("Commander: with Tatsugiri"))
        // Without one of them on the team, the last place never goes to the other.
        val no = DefaultTeamBuilder(b).choose(BuilderRequest(BuilderTask.AROUND, rest + MetaBrainFixture.usualTeam("whimsicott") + TeamSlot()), 5)
        assertTrue(no.all().none { it.speciesId == DONDOZO || it.set.ability == COMMANDER })
    }

    @Test fun builtTeamsHoldNothingOddAndTheSurpriseIsOne() {
        for (id in listOf("charizard", "incineroar")) {
            val safe = around(id).teams.filter { it.surprise == null }
            for (t in safe) for (i in t.slots.indices) {
                assertTrue("$id ${t.slots[i]}", !oddItem(b, t.slots, i))
                assertTrue("$id ${t.slots[i]}", t.slots[i].moves.filterNotNull().none { oddMove(b, t.slots, i, it) })
            }
            around(id).teams.filter { it.surprise != null }.forEach { s -> assertTrue(id, freshTeam(s.slots, safe.map { it.slots })) }
        }
    }

    @Test fun improveHasNoSwapForANewTeam() {
        for (id in listOf("charizard", "incineroar")) {
            val t = around(id).teams.first()
            val r = DefaultTeamBuilder(b).improve(BuilderRequest(BuilderTask.BETTER, t.slots, id))
            assertTrue("$id ${r.changes.map { "${it.from} -> ${it.to} ${it.gain}" }}", r.after.total - r.before.total < 2.0)
        }
    }

    private companion object {
        val brain: DefaultTeamBrain by lazy { MetaBrainFixture.brain }
        val built = HashMap<String, FinishedTeams>()
    }
}
