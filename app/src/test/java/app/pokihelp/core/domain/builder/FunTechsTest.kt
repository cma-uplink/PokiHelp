package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.cellsOn
import app.pokihelp.core.domain.brain.handUpFrom
import app.pokihelp.core.domain.brain.oddMove
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fun techs (0.80.0): what the page says is legal, real and kept by the builder; and the grade knows the plans among them. */
class FunTechsTest {
    private val b = MetaBrainFixture.brain
    private fun tech(id: String) = all.first { it.id == id }
    private fun request(t: FunTech) = BuilderRequest(BuilderTask.AROUND, t.slots + List(TEAM_SIZE - t.slots.size) { TeamSlot() }, battleSpecies(data, t.slots[t.star])!!.id)

    @Test fun everyTechIsLegalAndSaysWhatToDo() {
        assertEquals("${all.map { it.id }}", 26, all.size)
        assertEquals(all.size, all.map { it.name }.distinct().size)
        for (t in all) {
            assertTrue(t.id, t.slots.count { battleSpecies(data, it)?.isMega == true } <= 1)
            assertEquals(t.id, t.slots.mapNotNull { it.item }.size, t.slots.mapNotNull { it.item }.distinct().size)
            for (s in t.slots) {
                val species = data.speciesById.getValue(s.speciesId!!)
                assertTrue("${t.id} $s", s.moves.filterNotNull().all { it in species.learnset } && s.ability in abilityIds(species) && s.item !in data.notInChampionsItems)
                assertTrue("${t.id} locks", s.keep.all { s.moves[it] != null })
                assertFalse("${t.id} $s", s.item?.startsWith("choice") == true && t.id != "specs")
            }
            assertTrue(t.id, t.turns.size >= 2 && t.gain.isNotBlank() && t.stops.isNotBlank())
            for (x in t.turns + t.name + t.does + t.gain + t.stops) assertFalse("${t.id}: $x", '{' in x || '—' in x || Regex("Mega \\w+ Mega Evolves").containsMatchIn(x))
            assertTrue("${t.id} ${t.does}", t.does.length <= 90)
            for (o in t.also) assertFalse("${t.id} $o", o in t.slots.map { it.speciesId })
        }
        // The ones that work come first, and the weak ones are not hidden.
        assertEquals(all.map { it.works }.sortedDescending(), all.map { it.works })
        assertTrue(all.any { !it.works })
    }

    /** A plan wins the star duels it loses alone, and the grade reads the same duels. */
    @Test fun theGradeCountsThePlans() {
        for (id in listOf("speedswap", "afteryou", "simplebeam", "ragefist", "skillswap", "decorate", "dragoncheer", "beatup")) {
            val t = tech(id)
            val ms = t.slots.map { b.member(it)!! }
            val star = ms[t.star]
            assertTrue(id, star.cellsOn(ms, false, true).sum() > star.cells.sum())
            assertTrue(id, star.cellsRaised(star.handUpFrom(ms)!!.stages)!![0].count(::beats) > star.cells.count(::beats))
            // So no search calls the move that makes the plan an odd one.
            for ((i, s) in t.slots.withIndex()) for (k in s.keep) if (s.moves[k] in setOf("speedswap", "afteryou", "simplebeam", "skillswap", "decorate", "beatup")) assertFalse("$id ${s.moves[k]}", oddMove(b, t.slots, i, s.moves[k]!!))
        }
    }

    /** Haze and Knock Off do nothing to a Speed Swap or a Skill Swap. */
    @Test fun aSurpriseSaysWhatReallyStopsASwap() {
        for (id in listOf("speedswap", "skillswap")) {
            val stops = surprisePlan(b, tech(id).slots)!!.stops
            assertTrue("$id $stops", stops.any { it.startsWith("A Taunt on ") } && stops.none { "Haze" in it || "Knock Off" in it })
        }
    }

    @Test fun theBuiltTeamsKeepTheTech() {
        for (id in listOf("simplebeam", "lastresort")) {
            val t = tech(id)
            val teams = finishTech(DefaultTeamBuilder(b), request(t), t).teams
            assertTrue(id, teams.isNotEmpty())
            for (team in teams) {
                assertEquals(id, TEAM_SIZE, team.slots.count { it.speciesId != null })
                if (team.surprise == null) assertTrue("$id ${team.plays}", "Turn 1: ${t.turns[0]}." in team.plays && "start with" !in team.plays)
                for (s in t.slots) {
                    val now = team.slots.first { it.speciesId == s.speciesId }
                    assertTrue("$id $now", s.keep.all { s.moves[it] in now.moves } && (!s.locks.item || now.item == s.item))
                }
            }
            if (id == "lastresort") for (team in teams) assertEquals(listOf("fakeout", "lastresort"), team.slots.first { it.speciesId == "kangaskhan" }.moves.filterNotNull())
        }
    }

    private companion object { val all by lazy { funTechs(MetaBrainFixture.brain) } }
}
