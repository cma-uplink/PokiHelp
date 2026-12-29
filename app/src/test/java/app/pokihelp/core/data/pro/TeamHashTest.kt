package app.pokihelp.core.data.pro

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamHashTest {
    private val PINNED = "dde498fe7bfa" // SHA-1 of the canonical projection, worked out by hand
    private val chomp = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
    private val incin = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL)

    @Test fun stableTwelveHexChars() {
        val h = teamHash(listOf(chomp, incin))
        assertEquals(h, teamHash(listOf(chomp.copy(), incin.copy())))
        assertTrue(Regex("[0-9a-f]{12}").matches(h))
    }

    /** Pinned: a stored record's hash must never change (a new TeamSlot field, a Json setting) or team versions split. */
    @Test fun hashIsPinned() {
        assertEquals(PINNED, teamHash(listOf(chomp, incin)))
    }

    /** Champions has no Hardy: an old Hardy team now loads as Serious and must keep its hash, empty slots included. */
    @Test fun neutralNaturesHashAsTheOldHardy() {
        val hardy = """{"speciesId":"snorlax","nature":"HARDY"}"""
        val loaded = kotlinx.serialization.json.Json.decodeFromString(TeamSlot.serializer(), hardy)
        assertEquals(Nature.SERIOUS, loaded.nature)
        assertEquals(teamHash(listOf(chomp, incin, TeamSlot("snorlax", nature = Nature.HARDY))), teamHash(listOf(chomp, incin, loaded)))
        assertEquals(teamHash(listOf(TeamSlot(nature = Nature.HARDY))), teamHash(listOf(TeamSlot())))
    }

    @Test fun orderAndContentChangeTheHash() {
        val h = teamHash(listOf(chomp, incin))
        assertNotEquals(h, teamHash(listOf(incin, chomp)))
        assertNotEquals(h, teamHash(listOf(chomp.copy(item = "choicescarf"), incin)))
        assertNotEquals(h, teamHash(listOf(chomp, incin, TeamSlot()))) // empty slots count
    }

    /** The key a team's record is kept under: a nature or Stat Point change keeps it, anything else starts a new one. */
    @Test fun theVersionKeyLeavesNatureAndStatPointsOut() {
        val k = versionKey(listOf(chomp, incin))
        assertTrue(Regex("[0-9a-f]{12}").matches(k))
        assertEquals(k, versionKey(listOf(chomp.copy(nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0)), incin)))
        for (other in listOf(chomp.copy(item = "choicescarf"), chomp.copy(ability = "sandveil"), chomp.copy(moves = listOf("dragonclaw", null, null, null)), chomp.copy(speciesId = "gible")))
            assertNotEquals("$other", k, versionKey(listOf(other, incin)))
    }

    /** Dragging a member or a move to another place is the same team; a move changed and changed back is too. */
    @Test fun theVersionKeyDoesNotDependOnAnyOrder() {
        val four = chomp.copy(moves = listOf("dragonclaw", "earthquake", "protect", null))
        val k = versionKey(listOf(four, incin))
        assertEquals("members", k, versionKey(listOf(incin, four)))
        assertEquals("moves", k, versionKey(listOf(four.copy(moves = listOf(null, "protect", "dragonclaw", "earthquake")), incin)))
        val changed = four.copy(moves = four.moves.map { if (it == "protect") "rockslide" else it })
        assertNotEquals(k, versionKey(listOf(changed, incin)))
        assertEquals(k, versionKey(listOf(changed.copy(moves = changed.moves.map { if (it == "rockslide") "protect" else it }), incin)))
        assertNotEquals("a move of another member", k, versionKey(listOf(four.copy(moves = incin.moves), incin.copy(moves = four.moves))))
    }
}
