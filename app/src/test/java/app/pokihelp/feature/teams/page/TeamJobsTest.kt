package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pro team checks (2026-12-25): every Pokémon attacks, an answer to Trick Room, Protect exceptions. */
class TeamJobsTest {
    private val data = RealData.data
    private fun jobs(slots: List<TeamSlot>, doubles: Boolean = true) = teamJobs(data, slots, doubles).associateBy { it.kind }
    private fun mon(id: String, vararg moves: String, ability: String? = null, item: String? = null) =
        TeamSlot(id, ability, item, moves = moves.toList() + List(4 - moves.size) { null })
    private val fast = listOf(
        mon("garchomp", "earthquake", "protect", "dragonclaw", "rockslide"), mon("arcanine", "flareblitz", "protect", "closecombat", "extremespeed"),
        mon("rillaboom", "woodhammer", "protect", "grassyglide", "fakeout"), mon("rotomwash", "hydropump", "protect", "thunderbolt", "voltswitch"),
        mon("whimsicott", "moonblast", "protect", "tailwind", "encore"),
    )
    private fun six(sixth: TeamSlot) = fast + sixth

    @Test fun attacksJobMissingNamesTheStatusOnlyMember() {
        val team = six(mon("clefable", "softboiled", "protect", "helpinghand", "thunderwave"))
        val j = jobs(team).getValue(JobKind.ATTACKS)
        assertEquals(JobStatus.MISSING, j.status)
        assertEquals("Clefable has no attacking move", j.note)
        val two = jobs(team.map { if (it.speciesId == "whimsicott") mon("whimsicott", "tailwind", "protect", "encore", "taunt") else it }).getValue(JobKind.ATTACKS)
        assertEquals("Whimsicott and Clefable have no attacking move", two.note)
        val done = jobs(six(mon("kingambit", "suckerpunch", "protect", "ironhead", "kowtowcleave"))).getValue(JobKind.ATTACKS)
        assertEquals(JobStatus.DONE, done.status)
        assertEquals("All six have an attacking move.", done.note)
        assertNull(jobs(fast).get(JobKind.ATTACKS)) // shown only once six are filled
        assertNull(jobs(team.take(5) + TeamSlot()).get(JobKind.ATTACKS))
        // A free move place could still hold an attack: Not yet, never Missing.
        val open = jobs(six(mon("clefable", "softboiled", "protect"))).getValue(JobKind.ATTACKS)
        assertEquals(JobStatus.NOT_YET, open.status)
        assertEquals("Clefable has a free move for an attack.", open.note)
    }

    @Test fun trickRoomAnswer() {
        val none = jobs(fast.map { if (it.speciesId == "whimsicott") mon("whimsicott", "moonblast", "protect", "tailwind", "helpinghand") else it }).getValue(JobKind.TRICK_ROOM_ANSWER)
        assertEquals(JobStatus.MISSING, none.status) // zeroSlowIsMissing
        assertEquals("Taunt, Imprison, your own Trick Room or two slow Pokémon answer it.", none.note)
        val one = jobs(fast + mon("kingambit", "suckerpunch", "protect", "ironhead", "kowtowcleave")).getValue(JobKind.TRICK_ROOM_ANSWER)
        assertEquals(JobStatus.PARTLY, one.status) // oneSlowIsPartly
        val two = jobs(fast + mon("kingambit", "suckerpunch", "protect", "ironhead", "kowtowcleave") + mon("torkoal", "eruption", "protect", "earthpower", "yawn")).getValue(JobKind.TRICK_ROOM_ANSWER)
        assertEquals(JobStatus.DONE, two.status) // twoSlowIsDone
        val taunt = jobs(fast.map { if (it.speciesId == "whimsicott") mon("whimsicott", "moonblast", "protect", "tailwind", "taunt") else it }).getValue(JobKind.TRICK_ROOM_ANSWER)
        assertEquals(JobStatus.DONE, taunt.status) // tauntIsDone
        assertTrue(taunt.who.any { "Taunt" in it.how })
        val roar = jobs(fast.map { if (it.speciesId == "garchomp") mon("garchomp", "earthquake", "protect", "dragonclaw", "roar") else it }).getValue(JobKind.TRICK_ROOM_ANSWER)
        assertEquals(JobStatus.PARTLY, roar.status)
        assertEquals("Answer to Trick Room", JobKind.TRICK_ROOM_ANSWER.label)
        assertEquals("Every Pokémon attacks", JobKind.ATTACKS.label)
    }

    @Test fun trickRoomJobHiddenInSingles() {
        assertNull(jobs(fast, doubles = false).get(JobKind.TRICK_ROOM_ANSWER))
        assertNotNull(jobs(fast, doubles = true).get(JobKind.TRICK_ROOM_ANSWER))
    }

    @Test fun choiceAndVestHoldersCountForProtect() {
        val bare = listOf(
            mon("garchomp", "earthquake", "dragonclaw", "rockslide", "swordsdance", item = "choicescarf"),
            mon("rotomwash", "hydropump", "thunderbolt", "voltswitch", "willowisp", item = "choicespecs"),
            mon("kingambit", "suckerpunch", "ironhead", "kowtowcleave", "swordsdance", item = "assaultvest"),
            mon("incineroar", "flareblitz", "protect", "fakeout", "knockoff"),
        )
        val j = jobs(bare).getValue(JobKind.PROTECT)
        assertEquals(JobStatus.DONE, j.status)
        assertTrue(j.note!!.contains("Choice and Assault Vest holders don't need it"))
        // Without the exception the same team lacks Protect on three of four.
        val plain = bare.map { it.copy(item = "lifeorb") }
        assertEquals(JobStatus.PARTLY, jobs(plain).getValue(JobKind.PROTECT).status)
    }
}
