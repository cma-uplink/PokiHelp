package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import app.pokihelp.core.domain.brain.ImproveRules
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.fitsPlan
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Fix sheet's changes on real teams, against every top threat: only real gains, and only what Improve team would allow too. */
class FixOptionsTest {
    private val data = RealData.data
    private val brain: DefaultTeamBrain = MetaBrainFixture.brain
    private val owner = ImproveOwnerTeamTest.ownerTeam
    private val real = MetaBrainFixture.tournaments.tournaments.flatMap { it.teams }.map { it.slots }.filter { t -> t.size == 6 }.take(3)
    private val foes = threatSets(MetaBrainFixture.usageFile.doubles!!, data, 8).map { WatchCandidate(it, null, 0.0) }

    /** Each option for [team] with the team it makes. */
    private fun fixes(team: Team, brain: DefaultTeamBrain = this.brain): List<Pair<FixOption, List<TeamSlot>>> = foes.flatMap { foe ->
        val first = fixOptions(brain, data, team, foe.threat)
        assertEquals("most gained first", first.sortedByDescending { it.gain }.map { it.spoken }, first.map { it.spoken })
        (first + listOfNotNull(bestFix(brain, data, team, foe.id))).map { it to it.apply(team)!!.team.slots }
    }

    @Test fun everyOptionGainsAndKeepsTheTeamsRules() {
        var seen = 0
        for (slots in real + listOf(owner)) {
            val rules = ImproveRules(data, slots, brain::member, brain.bans)
            val megaAt = slots.indexOfFirst { battleSpecies(data, it)?.isMega == true }
            for ((o, next) in fixes(Team("t", "Team", slots))) {
                seen++
                val i = next.indices.single { next[it] != slots[it] }
                assertTrue("${o.spoken} gains ${o.gain}", gainText(o.gain!!).second == true)
                assertEquals("${o.spoken}: the gain is the score's", brain.score(next).total - brain.score(slots).total, o.gain!!, 0.05)
                assertTrue("${o.spoken} is allowed", rules.allowed(next) && fitsPlan(data, next, i, slots))
                if (i == megaAt && next[i].speciesId == slots[i].speciesId) assertEquals("${o.spoken} keeps the Mega Stone", slots[i].item, next[i].item)
            }
        }
        println("fix options seen: $seen")
        assertTrue("some team gets a fix", seen > 0)
    }

    @Test fun theOnlyTrickRoomSetterStays() {
        val at = owner.indexOfFirst { "trickroom" in it.moves }
        for ((o, next) in fixes(Team("t", "Team", owner))) assertTrue(o.spoken, next[at].speciesId == owner[at].speciesId || next.any { "trickroom" in it.moves })
    }

    @Test fun aLockedMoveKeepsItsPokemonAndTheMove() {
        // Each slot that a fix swaps out, with one of its moves locked: nobody swaps it out any more.
        for (slots in real + listOf(owner)) {
            val out = fixes(Team("t", "Team", slots)).map { (_, next) -> slots.indices.first { next[it] != slots[it] } }.toSet()
            for (i in out) {
                val at = slots[i].moves.indexOfFirst { it != null }
                val move = slots[i].moves[at]
                val locked = slots.mapIndexed { j, s -> if (j == i) s.copy(keep = setOf(at)) else s }
                for ((o, next) in fixes(Team("t", "Team", locked))) assertTrue(o.spoken, next[i].speciesId == slots[i].speciesId && move in next[i].moves)
            }
        }
    }

    @Test fun theAnchorStays() {
        for (slots in real + listOf(owner)) {
            val out = fixes(Team("t", "Team", slots)).mapNotNull { (_, next) -> slots.indices.firstOrNull { next[it].speciesId != slots[it].speciesId } }.toSet()
            for (i in out) {
                val name = app.pokihelp.feature.teams.brainui.builtAroundName(app.pokihelp.core.domain.displayName(data, slots[i].speciesId!!))
                assertEquals(slots[i].speciesId, app.pokihelp.feature.teams.page.anchorFromName(data, name, slots))
                for ((o, next) in fixes(Team("t", name, slots))) assertEquals(o.spoken, slots[i].speciesId, next[i].speciesId)
            }
        }
    }
}
