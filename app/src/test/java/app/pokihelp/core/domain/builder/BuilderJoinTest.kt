package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.builder.ChoiceFixtures.all
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real engines behind the one builder, joined as the app uses them. */
class BuilderJoinTest {
    private val builder = DefaultTeamBuilder(ChoiceFixtures.brain)

    /** The Mega's moves, one whole member and one item are locked. */
    private val team: List<TeamSlot> = ChoiceFixtures.meganium.mapIndexed { i, s ->
        when (i) {
            0 -> s.copy(keep = setOf(0, 1))
            2 -> s.copy(keep = setOf(0, 1, 2, 3), locks = SlotLocks(true, true, true, true, true))
            4 -> s.copy(locks = SlotLocks(item = true))
            else -> s
        }
    }

    private fun keepsLocks(label: String, next: List<TeamSlot>) {
        assertEquals("$label: the whole member", team[2], next[2])
        assertEquals("$label: the main Pokémon and its stone", team[0].speciesId to team[0].item, next[0].speciesId to next[0].item)
        assertEquals("$label: its locked moves", team[0].moves.take(2), next[0].moves.take(2))
        assertEquals("$label: an item locks its Pokémon too", team[4].speciesId to team[4].item, next[4].speciesId to next[4].item)
        assertTrue("$label: the only Trick Room", "trickroom" in next[3].moves)
    }

    @Test fun aGapGetsABestPickAndOthersAndNoLockChanges() {
        for (type in listOf("Flying", "Poison")) {
            val r = BuilderRequest(BuilderTask.FIX, team, limit = ChangeLimit.ANY, problem = BuilderProblem.Type(type))
            assertTrue(builder.check(r).conflicts.isEmpty())
            val found = builder.improve(r)
            val choice = found.choice!!
            ChoiceFixtures.print("Fix $type", choice)
            assertNotNull("$type: a best pick", choice.best)
            assertTrue("$type: others too, or why not", choice.alsoGood.isNotEmpty() || choice.shortBecause != null)
            keepsLocks("$type changes", applyChanges(team, found.changes))
            found.more.forEach { keepsLocks("$type more", applyChanges(team, listOf(it))) }
            choice.all().forEach { keepsLocks("$type ${it.speciesId}", it.slots) }
        }
    }

    @Test fun aJobNobodyElseDoesIsSaidInsteadOfACost() {
        val c = builder.choose(BuilderRequest(BuilderTask.FIX, team, limit = ChangeLimit.ANY, problem = BuilderProblem.Type("Flying")), 5)
        ChoiceFixtures.print("Swampert's place", c)
        assertNull(c.best)
        assertTrue(c.shortBecause, "Swampert" in c.shortBecause!! && "only" in c.shortBecause)
    }

    @Test fun aHandPickTakesNoLockedPlace() {
        val r = BuilderRequest(BuilderTask.BETTER, team, limit = ChangeLimit.SETS, ownedOnly = true)
        val v = builder.ownChoice(r, "tyranitar")
        assertTrue("limits don't bind the player's own hand", v.place in setOf(1, 5))
        keepsLocks("own", v.slots!!)
        assertNull("on a locked place it can't", builder.ownChoice(r, "tyranitar", 2).slots)
        assertEquals("the place the player points at", 3, builder.ownChoice(r, "tyranitar", 3).place)
        // The team with it is the next question's start.
        assertEquals(v.slots, builder.step(BuilderRequest(BuilderTask.AROUND, v.slots!!, limit = ChangeLimit.ANY), BuildStep.STOPS).slots)
    }

    @Test fun whoWasAllowedToGoMayGo() {
        val three = r(BuilderStyle.TAILWIND)
        val need = builder.check(three).style ?: return // the team can play it already
        assertTrue(need.allowed.release.containsAll(need.protectedSlots))
        assertNull("not asked twice", builder.check(need.allowed).style)
        assertEquals(BuilderStyle.ANY, need.kept.style)
    }

    private fun r(style: BuilderStyle) = BuilderRequest(BuilderTask.BETTER, team, limit = ChangeLimit.SETS, style = style)
}
