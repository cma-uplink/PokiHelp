package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest.Companion.ownerTeam
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.applyChanges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The kinds of lock, how each is set, and what it keeps. */
internal enum class LockKind(val on: (TeamSlot) -> TeamSlot, val part: (TeamSlot) -> Any?) {
    POKEMON({ it.copy(locks = SlotLocks(pokemon = true)) }, { it.item.takeIf { i -> i == "meganiumite" } }),
    MOVE({ it.copy(keep = setOf(1)) }, { it.moves[1] }),
    ITEM({ it.copy(locks = SlotLocks(item = true)) }, { it.item }),
    ABILITY({ it.copy(locks = SlotLocks(ability = true)) }, { it.ability }),
    NATURE({ it.copy(locks = SlotLocks(nature = true)) }, { it.nature }),
    POINTS({ it.copy(locks = SlotLocks(points = true)) }, { it.sp }),
}

/** A choice that breaks every lock it can, beside one that adds nothing: the builder has to keep the first from the player. */
internal fun wildChoice(r: BuilderRequest): BuilderChoice {
    fun pick(place: Int, s: TeamSlot) = BuilderPick(s.speciesId!!, place, s, HelpKind.FILLS, emptyList(), emptyList(), 1.0, r.slots.toMutableList().also { it[place] = s })
    return BuilderChoice("Test", pick(4, mon("incineroar", "fakeout")), listOf(pick(3, mon("garchomp", "earthquake")), pick(5, r.slots[5].copy(shiny = true))))
}

/** One builder, Task 1: what is locked never changes, in any task. */
class LockGuardTest {
    private val brain = MetaBrainFixture.brain

    private fun guard(slots: List<TeamSlot>, limit: ChangeLimit = ChangeLimit.ANY) = LockGuard.of(data, BuilderRequest(BuilderTask.BETTER, slots, limit = limit))

    private fun problem(task: BuilderTask) = if (task == BuilderTask.FIX) BuilderProblem.Foe("sneasler") else null

    private fun holds(kind: LockKind, task: BuilderTask) {
        // Two members keep no lock, so there is something left to change around the locked ones.
        val slots = ownerTeam.mapIndexed { i, s -> if (i == 1 || i == 5) s else kind.on(s) }
        val r = BuilderRequest(task, slots, limit = ChangeLimit.ANY, problem = problem(task))
        val out = builderImprove(brain, r) { q, _, _ -> wildChoice(q) }
        val end = applyChanges(slots, out.changes)
        val teams = listOf(end) + out.changes.map { applyChanges(slots, listOf(it)) } + out.more.map { applyChanges(end, listOf(it)) } +
            listOfNotNull(out.choice?.best).plus(out.choice?.alsoGood.orEmpty()).map { it.slots }
        println("$kind $task: ${"%.1f".format(out.before.total)} -> ${"%.1f".format(out.after.total)} ${out.changes.map { "${it.who} ${it.from} -> ${it.to}" }} more ${out.more.size} | ${out.lockCost} | ${out.verdict}")
        for (t in teams) for (i in slots.indices) if (slots[i].anyLock) {
            assertEquals("$kind $task: the Pokémon stays", slots[i].speciesId, t[i].speciesId)
            assertEquals("$kind $task: the locked part of ${slots[i].speciesId}", kind.part(slots[i]), kind.part(t[i]))
        }
        for (i in slots.indices) if (end[i].speciesId == slots[i].speciesId) {
            assertEquals("the marks stay", slots[i].locks, end[i].locks)
            assertEquals("the marks stay", slots[i].keep, end[i].keep)
        }
        assertEquals("the score of exactly these changes", brain.score(end).total, out.after.total, 1e-6)
        if (out.choice != null) assertEquals("only the pick that keeps the locks", listOf(5), listOfNotNull(out.choice!!.best).plus(out.choice!!.alsoGood).map { it.place })
    }

    private fun every(task: BuilderTask) = LockKind.entries.forEach { holds(it, task) }

    @Test fun betterKeepsEveryLock() = every(BuilderTask.BETTER)
    @Test fun metaKeepsEveryLock() = every(BuilderTask.META)
    @Test fun fixKeepsEveryLock() = every(BuilderTask.FIX)
    @Test fun tuneKeepsEveryLock() = every(BuilderTask.TUNE)

    private val chomp = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "protect"))

    @Test fun aDetailLockKeepsThePokemonAndAPokemonLockFreesTheSet() {
        for (kind in LockKind.entries) {
            val slots = listOf(kind.on(chomp)) + ownerTeam.drop(1)
            val g = guard(slots)
            assertTrue("$kind", 0 in g.frozen)
            assertFalse("$kind", g.allows(slots.toMutableList().also { it[0] = mon("incineroar", "fakeout") }))
        }
        val slots = listOf(LockKind.POKEMON.on(chomp)) + ownerTeam.drop(1)
        assertTrue(guard(slots).allows(slots.toMutableList().also { it[0] = it[0].copy(item = "lifeorb", nature = Nature.ADAMANT, sp = Stats.ZERO) }))
        val mega = listOf(LockKind.POKEMON.on(ownerTeam[0])) + ownerTeam.drop(1)
        assertFalse("its Mega Stone stays", guard(mega).allows(mega.toMutableList().also { it[0] = it[0].copy(item = "lifeorb") }))
        assertEquals("meganiumite", guard(mega).restore(mega.toMutableList().also { it[0] = it[0].copy(item = "lifeorb") })[0].item)
    }

    @Test fun restorePutsLockedDetailsBack() {
        val locked = chomp.copy(keep = setOf(0, 3), locks = SlotLocks(item = true, nature = true))
        val slots = listOf(locked) + ownerTeam.drop(1)
        val g = guard(slots)
        // Protect moved to the front, Earthquake gone: both go back to their places, nothing stands twice.
        val next = slots.toMutableList().also { it[0] = locked.copy(item = "lifeorb", nature = Nature.ADAMANT, sp = Stats.ZERO, moves = listOf("protect", "outrage", "rockslide", "stoneedge"), locks = SlotLocks.NONE, keep = emptySet()) }
        val back = g.restore(next)[0]
        assertEquals(listOf("earthquake", "outrage", "rockslide", "protect"), back.moves)
        assertEquals("choicescarf", back.item)
        assertEquals(Nature.JOLLY, back.nature)
        assertEquals(Stats.ZERO, back.sp)
        assertEquals(locked.locks, back.locks)
        assertEquals(locked.keep, back.keep)
        assertTrue(g.allows(g.restore(next)))
        // Another Pokémon never takes over the marks, nor comes into a frozen place.
        assertEquals("garchomp", g.restore(slots.toMutableList().also { it[0] = mon("incineroar", "fakeout") })[0].speciesId)
        assertEquals(SlotLocks.NONE, g.restore(slots.toMutableList().also { it[1] = mon("incineroar", "fakeout").copy(locks = SlotLocks(item = true)) })[1].locks)
    }

    @Test fun aChangeLeavesTheSlotsOwnMarksAlone() {
        val slots = listOf(chomp) + ownerTeam.drop(1)
        val c = guard(slots).safe(Change(0, ChangeKind.SET, "Garchomp", "", "", "") { it.copy(nature = Nature.ADAMANT, item = "lifeorb", keep = emptySet(), locks = SlotLocks.NONE) })
        // Locked after the change was worked out: the lock holds, and the rest of the change is made.
        val now = chomp.copy(shiny = true, keep = setOf(1), locks = SlotLocks(item = true))
        assertEquals(now.copy(nature = Nature.ADAMANT), c.apply(now))
    }

    @Test fun theLimitCountsSwapsOnly() {
        val two = ownerTeam.toMutableList().also { it[4] = mon("incineroar", "fakeout"); it[5] = mon("garchomp", "earthquake") }
        val three = two.toMutableList().also { it[1] = mon("kingambit", "suckerpunch") }
        assertFalse(guard(ownerTeam, ChangeLimit.SETS).allows(two))
        assertTrue(guard(ownerTeam, ChangeLimit.FEW).allows(two))
        assertFalse(guard(ownerTeam, ChangeLimit.FEW).allows(three))
        assertTrue(guard(ownerTeam, ChangeLimit.ANY).allows(three))
        val gap = ownerTeam.toMutableList().also { it[5] = TeamSlot() }
        assertTrue("an empty place is free", guard(gap, ChangeLimit.SETS).allows(gap.toMutableList().also { it[5] = mon("garchomp", "earthquake") }))
    }

    @Test fun theMainPokemonAndTheOnlySetterStay() {
        for (i in listOf(0, 3)) assertFalse(guard(ownerTeam).allows(ownerTeam.toMutableList().also { it[i] = mon("garchomp", "earthquake") }))
        assertFalse("nor does the setter drop Trick Room", guard(ownerTeam).allows(ownerTeam.toMutableList().also { it[3] = it[3].copy(moves = listOf("foulplay", "helpinghand", "psychic", "protect")) }))
        val heatran = LockGuard.of(data, BuilderRequest(BuilderTask.BETTER, ownerTeam, main = "heatran", limit = ChangeLimit.ANY))
        assertTrue(4 in heatran.frozen)
        assertFalse(0 in heatran.frozen)
    }
}
