package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest.Companion.ownerTeam
import app.pokihelp.core.domain.brain.MetaBrainFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One builder, Task 1: what is settled before any search. */
class BuilderChecksTest {
    private val brain = MetaBrainFixture.brain
    private fun check(slots: List<TeamSlot>, style: BuilderStyle = BuilderStyle.ANY, limit: ChangeLimit = ChangeLimit.FEW, main: String? = null) =
        builderCheck(brain, BuilderRequest(BuilderTask.BETTER, slots, main = main, limit = limit, style = style))

    private fun List<TeamSlot>.with(i: Int, change: (TeamSlot) -> TeamSlot) = toMutableList().also { it[i] = change(it[i]) }

    @Test fun anItemLockedTwiceIsNamed() {
        val slots = ownerTeam.with(3) { it.copy(item = "sitrusberry", locks = SlotLocks(item = true)) }.with(5) { it.copy(locks = SlotLocks(item = true)) }
        val c = check(slots).conflicts.single()
        println(c.text)
        assertEquals(setOf(3, 5), c.slots)
        for (word in listOf("Farigiraf", "Primarina", "Sitrus Berry")) assertTrue(c.text, word in c.text)
        // Locked on one of them only: the other may get another item.
        assertTrue(check(slots.with(5) { it.copy(locks = SlotLocks.NONE) }).conflicts.isEmpty())
    }

    @Test fun aLockedMoveItCannotLearnIsNamed() {
        val slots = ownerTeam.with(4) { it.copy(moves = listOf("heatwave", "surf", "flashcannon", "protect"), keep = setOf(1)) }
        val c = check(slots).conflicts.single()
        println(c.text)
        assertEquals(setOf(4), c.slots)
        assertTrue(c.text, "Heatran" in c.text && "Surf" in c.text)
        assertTrue(check(slots.with(4) { it.copy(keep = setOf(0)) }).conflicts.isEmpty())
    }

    @Test fun twoLockedMegaStonesAreNamed() {
        val slots = ownerTeam.with(0) { it.copy(locks = SlotLocks(pokemon = true)) }.with(1) { mon("venusaur", "sludgebomb", item = "venusaurite").copy(locks = SlotLocks(item = true)) }
        val c = check(slots).conflicts.single()
        println(c.text)
        assertEquals(setOf(0, 1), c.slots)
        assertTrue(c.text, "Meganium" in c.text && "Venusaur" in c.text)
    }

    @Test fun aStyleThatNeedsMoreThanAllowedIsSaidFirst() {
        for (limit in ChangeLimit.entries) {
            val need = check(ownerTeam, BuilderStyle.TAILWIND, limit).style
            assertNotNull("$limit: Farigiraf's Trick Room has to go", need)
            println("$limit: ${need!!.text}")
            assertTrue(need.swaps > 0)
            assertTrue(need.allowed.limit.members >= need.swaps)
            assertEquals(setOf(3), need.protectedSlots)
            assertTrue(need.text, "Farigiraf" in need.text)
            assertEquals(BuilderStyle.TAILWIND, need.allowed.style)
            assertNull("allowed: nothing left to ask", builderCheck(brain, need.allowed).style)
            assertEquals(BuilderStyle.ANY, need.kept.style)
            assertEquals(BuilderCheck(), builderCheck(brain, need.kept))
        }
    }

    @Test fun aStyleTheTeamHasNeedsNothing() {
        assertNull(check(ownerTeam, BuilderStyle.TRICK_ROOM, ChangeLimit.SETS).style)
        assertNull(check(ownerTeam, BuilderStyle.ANY, ChangeLimit.SETS).style)
        val wind = MetaBrainFixture.usualTeam("dragapult", "whimsicott", "sneasler", "basculegion", "rillaboom", "kingambit").with(1) { it.copy(moves = listOf("moonblast", "encore", "tailwind", "protect")) }
        assertNull(check(wind, BuilderStyle.TAILWIND, ChangeLimit.SETS).style)
    }

    @Test fun everyStyleAsksOnceAtMost() {
        for (style in BuilderStyle.entries) for (limit in ChangeLimit.entries) {
            val c = check(ownerTeam, style, limit)
            c.style?.let { need ->
                println("$style $limit: ${need.swaps} ${need.protectedSlots} ${need.text}")
                assertNull("$style $limit", builderCheck(brain, need.allowed).style)
            }
            assertTrue("$style $limit: ${c.conflicts}", c.conflicts.isEmpty())
        }
    }

    @Test fun aLockThatRulesTheStyleOutIsAConflict() {
        val c = check(ownerTeam.with(3) { it.copy(keep = setOf(0)) }, BuilderStyle.TAILWIND, ChangeLimit.ANY)
        println(c.conflicts.single().text)
        assertEquals(setOf(3), c.conflicts.single().slots)
        assertNull(c.style)
        val all = check(ownerTeam.map { it.copy(locks = SlotLocks(pokemon = true)) }, BuilderStyle.BOTH, ChangeLimit.ANY)
        println(all.conflicts.single().text)
        assertTrue(all.conflicts.single().text, "locked" in all.conflicts.single().text)
    }

    @Test fun emptyPlacesFillTheNeed() {
        val four = ownerTeam.take(4) + List(2) { TeamSlot() }
        assertNull(check(four, BuilderStyle.BOTH, ChangeLimit.SETS).style)
    }
}
