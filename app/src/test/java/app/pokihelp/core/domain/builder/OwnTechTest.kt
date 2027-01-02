package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.teamPlan
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A tech for the player's own team (0.82.0): told only when the grade goes up with it. */
class OwnTechTest {
    private val b = MetaBrainFixture.brain
    private val dozo = MetaBrainFixture.usualTeam("dondozo", "tatsugiri", "dragonite", "rillaboom", "heatran", "sneasler")
    private val sun = MetaBrainFixture.usualTeam("torkoal", "dragonite", "rillaboom", "sneasler", "garchomp")

    private fun check(team: List<TeamSlot>, t: OwnTech) {
        val six = (team + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
        assertTrue("${t.before} to ${t.after}", t.after >= t.before + 1.0)
        assertNull(improveClash(b.data, t.to, six))
        assertTrue(six.indices.count { six[it].speciesId != t.to[it].speciesId } <= 1)
        assertTrue(t.line, t.tech.slots.all { s -> t.to.first { it.speciesId == s.speciesId }.item != null })
        // A Mega changes for its own sake only.
        val star = t.tech.slots[t.tech.star].speciesId
        for (s in six) if (battleSpecies(b.data, s)?.isMega == true && s.speciesId != star) assertEquals(t.line, s.moves, t.to.first { it.speciesId == s.speciesId }.moves)
        // What the line promises is what the Game plan starts with.
        assertNotNull(t.line, gamePlan(b, t.to)?.partner)
        assertTrue(t.line, '—' !in t.line && t.tech.name in t.line)
    }

    /** Real teams: whatever it says holds, and most of them hear nothing. */
    @Test fun whatItSaysHolds() {
        val found = (b.context.metaTeams.take(10).map { it.slots } + listOf(dozo, sun)).mapNotNull { s -> ownTech(b, s)?.also { check(s, it) } }
        println("OWN " + found.joinToString("\nOWN ") { t -> "${t.line} | ${t.before} > ${t.after} | add=${t.add} leaves=${t.leaves} changed=${t.changed} ${t.to.filter { s -> t.tech.slots.any { it.speciesId == s.speciesId } }.map { it.speciesId + "@" + it.item + it.moves }}" })
        assertTrue("${found.size}", found.size <= 8)
        // No one Pokémon is everybody's answer.
        assertTrue(found.groupingBy { it.add }.eachCount().toString(), found.groupingBy { it.add }.eachCount().values.all { it <= 3 })
    }

    @Test fun aTeamWithAPlanHearsNothing() {
        val t = techsOf(b).first { it.id == "speedswap" }
        val team = t.slots + MetaBrainFixture.usualTeam("dragonite", "rillaboom", "sneasler", "garchomp")
        assertNotNull(teamPlan(b, team))
        assertNull(ownTech(b, team))
    }

    /** What the player locked stays as it is, and so does the Pokémon the team is for. */
    @Test fun locksAndTheMainStay() {
        val locked = sun.map { it.copy(locks = SlotLocks(pokemon = true, item = true, ability = true, nature = true, points = true), keep = setOf(0, 1, 2, 3)) }
        ownTech(b, locked)?.let { t -> assertEquals(locked, t.to.take(locked.size)) }
        assertNull(ownTech(b, emptyList()))
        assertNull(ownTech(b, sun.take(2)))
    }
}
