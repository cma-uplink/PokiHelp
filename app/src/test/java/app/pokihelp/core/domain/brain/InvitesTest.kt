package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.feature.teams.page.inviteLine
import app.pokihelp.feature.teams.page.inviteSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Preview plan 0.51.0, Task 1: what a team makes the foe bring and leave out. */
class InvitesTest {
    private val brain get() = MetaBrainFixture.brain
    private val owner get() = ImproveOwnerTeamTest.ownerTeam
    private val ladder by lazy {
        MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit").map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it }
    }
    private val library by lazy { brain.context.library.map { it.slots } }

    private fun print(label: String, slots: List<TeamSlot>) = invites(brain, slots).also { r ->
        fun line(i: Invite) = "${i.foe.name} ${i.brought}/${i.seen} usual ${"%.2f".format(i.usual)}${if (i.beaten) "" else " NOT BEATEN"}${if (i.top) "" else " (not in the top)"}"
        println("INVITE $label ${slots.mapNotNull { it.speciesId }}: in ${r?.drawsIn?.map(::line)} home ${r?.keepsHome?.map(::line)}")
    }

    @Test fun everyRowKeepsItsLimits() {
        val t0 = System.nanoTime()
        val teams = listOf("owner" to owner, "27-0" to ladder) + listOf(0, 4, 9).map { "library $it" to library[it] }
        val rows = teams.map { (l, t) -> print(l, t)!! }
        println("INVITE ms ${(System.nanoTime() - t0) / 1_000_000}")
        val t1 = System.nanoTime()
        invites(brain, owner.reversed())
        println("INVITE next team ms ${(System.nanoTime() - t1) / 1_000_000}")
        assertTrue("some team draws a foe in or keeps one home", rows.any { it.drawsIn.isNotEmpty() || it.keepsHome.isNotEmpty() })
        for (r in rows) {
            assertEquals(brain.context.library.size, r.teams)
            assertTrue(r.drawsIn.size <= MAX_INVITES && r.keepsHome.size <= MAX_INVITES)
            for (i in r.drawsIn + r.keepsHome) assertTrue(i.foe.name, i.seen >= INVITE_MIN_TEAMS && i.brought in 0..i.seen)
            r.drawsIn.forEach { assertTrue(it.foe.name, it.share - it.usual >= INVITE_SHIFT - 1e-9) }
            r.keepsHome.forEach { assertTrue(it.foe.name, it.usual - it.share >= INVITE_SHIFT - 1e-9) }
        }
    }

    /** The foe sees six species, not their sets: other moves, items and points on the user's side change nothing but [Invite.beaten]. */
    @Test fun theFoeAnswersTheUsualSets() {
        fun picks(r: Invites?) = r!!.let { (it.drawsIn + it.keepsHome).map { i -> Triple(i.foe.form.id, i.brought, i.seen) } }
        val odd = owner.map { it.copy(item = null, moves = listOf("protect", null, null, null)) }
        assertEquals(picks(invites(brain, owner)), picks(invites(brain, odd)))
        assertTrue("Protect alone beats nothing", invites(brain, odd)!!.drawsIn.none { it.beaten })
    }

    /** "Don't suggest" is about the user's own team, not about what the foe expects to see. */
    @Test fun theDontSuggestListChangesNothing() {
        val blocks = owner.flatMap { s -> s.moves.filterNotNull().map { Block(BlockKind.MOVE, it) } + listOfNotNull(s.item?.let { Block(BlockKind.ITEM, it) }) }.toSet()
        val strict = DefaultTeamBrain(brain.context.copy(blocks = blocks), brain.duels)
        fun picks(r: Invites?) = r!!.let { (it.drawsIn + it.keepsHome).map { i -> Triple(i.foe.form.id, i.brought, i.seen) } }
        assertEquals(picks(invites(brain, owner)), picks(invites(strict, owner)))
    }

    @Test fun beatenIsWhatTheThreatsTabSays() {
        for (t in listOf(owner, ladder) + library.take(6)) for (i in invites(brain, t)!!.drawsIn.filter { it.top })
            assertEquals(i.foe.name, worstMatchups(brain, t).first { it.foe.form.id == i.foe.form.id }.beatenBy.isNotEmpty(), i.beaten)
    }

    @Test fun theRowSaysTheNumbers() {
        val sneasler = brain.threats.first { it.id == "sneasler" }
        val won = Invite(sneasler, 9, 10, 0.62, beaten = true, top = true)
        assertEquals("Draws in Sneasler: 9 of 10 top teams with it bring it, usually 62%. You beat it", inviteLine(won, true))
        assertEquals("Draws in Sneasler: 9 of 10 top teams with it bring it, usually 62%. You don't beat it", inviteLine(won.copy(beaten = false), true))
        assertEquals("Keeps home Sneasler: 2 of 10 top teams with it bring it, usually 62%", inviteLine(won.copy(brought = 2), false))
        assertEquals("Draws in Sneasler", inviteSummary(Invites(listOf(won), emptyList(), 20)))
        assertNull("the row is hidden", inviteSummary(Invites(emptyList(), emptyList(), 20)))
    }

    @Test fun nothingWithoutATeamOrTopTeams() {
        assertNull(invites(brain, emptyList()))
        assertNull(invites(brain, owner.take(3)))
        assertNull("no moves", invites(brain, owner.map { it.copy(moves = List(4) { null }) }))
        assertNotNull(invites(brain, owner.take(4) + List(2) { TeamSlot() }))
        assertNull("no tournament teams", invites(BrainFixtures.brain(), owner))
        assertNull("Singles", invites(BrainFixtures.brain(doubles = false), owner))
        assertFalse(brain.context.library.isEmpty())
        invites(brain, listOf(mon("ditto", "transform"), mon("garchomp", "protect"), mon("incineroar", "fakeout"), mon("milotic", "recover")))
    }
}
