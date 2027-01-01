package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.DefaultTeamBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-12-31: what the app suggests is checked against what players run. */
class PlayedSetsTest {
    private val b = MetaBrainFixture.brain

    @Test fun aMegaStartsWithTheAbilityPlayersGiveIt() {
        assertEquals("chlorophyll", b.choice.startAbility(data.speciesById.getValue("venusaur")))
        assertEquals("lightningrod", b.choice.startAbility(data.speciesById.getValue("raichu")))
    }

    @Test fun aRareItemGivesWayToAUsualOneThatIsFree() {
        val heatran = b.proposed(data.speciesById.getValue("heatran"))
        val usual = b.usualItems(heatran)
        assertTrue("airballoon" !in usual)
        val picked = b.usualFirst(heatran, listOf("airballoon"), emptySet())
        assertTrue(picked.toString(), picked.isNotEmpty() && picked.all { it in usual })
        // Teammates hold every usual one: then what else there is.
        assertEquals(listOf("airballoon"), b.usualFirst(heatran, listOf("airballoon"), usual))
    }

    @Test fun aPokemonOnlyTournamentTeamsBringHasTheirSet() {
        val id = MetaBrainFixture.tournaments.tournaments.asSequence().flatMap { t -> t.teams.asSequence().flatMap { it.slots.asSequence() } }.mapNotNull { it.speciesId }
            .first { it in data.speciesById && b.context.usageFor(it) == null && b.choice.fromTeams(it) != null }
        assertNotNull(b.usageFor(id))
        val u = b.usageFor(id)!!
        assertTrue(u.moves.isNotEmpty())
    }

    @Test fun aTerrainMoveWaitsForATeamThatSetsIt() {
        val team = MetaBrainFixture.usualTeam("hatterene", "incineroar", "garchomp", "kingambit", "primarina", "heatran")
        val hat = team[0].copy(moves = listOf("expandingforce", "dazzlinggleam", "trickroom", "protect"))
        assertEquals(setOf("expandingforce"), idleTerrainMoves(hat, b.membersOf(team)))
        val set = team.toMutableList().also { it[0] = hat; it[1] = MetaBrainFixture.usualSets.getValue("indeedeef") }
        assertEquals(emptySet<String>(), idleTerrainMoves(hat, b.membersOf(set)))
    }

    @Test fun aSeedNeedsItsTerrain() {
        val team = MetaBrainFixture.usualTeam("hatterene", "incineroar", "garchomp", "kingambit", "primarina", "sneasler")
        assertTrue(idleSeed("psychicseed", b.membersOf(team)))
        assertTrue(!idleSeed("psychicseed", b.membersOf(team.toMutableList().also { it[1] = MetaBrainFixture.usualSets.getValue("indeedeef") })))
        assertTrue(!idleSeed("sitrusberry", b.membersOf(team)))
    }

    /** Whole teams built around three Pokémon: nothing in them that no player would bring. */
    @Test fun builtTeamsHoldTogether() {
        val wrong = listOf("rillaboom", "farigiraf", "garchomp").flatMap { id ->
            val open = listOf(TeamSlot(id, locks = SlotLocks(pokemon = true))) + List(TEAM_SIZE - 1) { TeamSlot() }
            DefaultTeamBuilder(b).finish(BuilderRequest(BuilderTask.AROUND, open, id)).teams.filter { it.surprise == null }.flatMap { t ->
                val ms = b.membersOf(t.slots)
                val room = ms.any { "trickroom" in it.moveIds }
                t.slots.flatMap { s ->
                    val m = b.member(s)!!
                    val held = t.slots.filter { it !== s }.mapNotNullTo(HashSet()) { it.item }
                    listOfNotNull(
                        "a terrain move without its terrain".takeIf { idleTerrainMoves(s, ms).isNotEmpty() },
                        "a seed without its terrain".takeIf { idleSeed(s.item, ms) },
                        "${s.nature} under Trick Room".takeIf { room && !m.support && m.slow && s.nature.plus == Stat.SPE },
                        "${s.item}, though a usual item is free".takeIf { b.usualItems(s).let { u -> u.isNotEmpty() && s.item !in u && s.item !in b.megaStones && b.usualFirst(s, emptyList(), held).isNotEmpty() } },
                    ).map { "$id: ${s.speciesId} $it" }
                }
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }
}
