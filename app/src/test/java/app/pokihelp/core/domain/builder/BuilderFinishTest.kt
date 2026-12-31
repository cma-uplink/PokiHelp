package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.pickPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test

/** "Finish it for me" and "Build me a strong team": up to three teams that play differently, every lock kept. */
class BuilderFinishTest {
    private val brain: DefaultTeamBrain get() = MetaBrainFixture.brain
    private val empty = List(TEAM_SIZE) { TeamSlot() }
    private val pinsir = TeamSlot("pinsir", item = "pinsirite", moves = listOf("thrash", "quickattack", null, null), keep = setOf(0, 1), locks = SlotLocks(pokemon = true))
    private fun place(vararg s: TeamSlot) = s.toList() + List(TEAM_SIZE - s.size) { TeamSlot() }
    private fun finish(r: BuilderRequest, b: DefaultTeamBrain = brain) = builderFinish(b, r)

    private fun check(f: FinishedTeams, kept: Int = 1, b: DefaultTeamBrain = brain) {
        assertTrue(f.teams.isNotEmpty())
        assertTrue(f.safe <= 3 && f.teams.size <= f.safe + 1)
        assertTrue("the Surprise team comes last", f.teams.take(f.safe).all { it.surprise == null })
        if (f.safe < 3) assertNotNull("fewer than three says why", f.fewer) else assertNull(f.fewer)
        f.teams.forEachIndexed { i, t ->
            val ids = t.slots.map { it.speciesId }
            assertEquals("six different Pokémon", TEAM_SIZE, ids.filterNotNull().distinct().size)
            val items = t.slots.mapNotNull { it.item }
            assertEquals("one of each item", items.size, items.distinct().size)
            assertTrue("everybody holds an item", items.size == TEAM_SIZE || kept > 0 && items.size >= TEAM_SIZE - 1)
            assertEquals("the real score", b.score(t.slots).total, t.score.total, 1e-6)
            assertTrue(t.plays.isNotBlank())
            assertTrue(t.beats.isNotEmpty())
            if (i > 0) assertNotNull(t.differs) else assertNull(t.differs)
            if (t.surprise == null) f.teams.take(f.safe).drop(i + 1).forEach { o -> assertTrue("shares at most three", kept > 3 || ids.count { id -> o.slots.any { it.speciesId == id } } <= 3) }
        }
        val safe = f.teams.take(f.safe).map { it.score.total }
        assertEquals("best first", safe.sortedDescending(), safe)
        f.teams.drop(f.safe).forEach { t ->
            val p = t.surprise!!
            assertTrue("about as good: ${t.score.total} beside ${safe[0]}", t.score.total >= safe[0] - 12)
            assertTrue(p.turns.isNotEmpty() && p.stops.isNotEmpty())
            assertEquals("the plan it is shown with is the one it has", p, surprisePlan(b, t.slots, f.teams.take(f.safe).map { it.slots }))
        }
    }

    @Test fun aStrongTeamFromNothing() {
        val f = finish(BuilderRequest(BuilderTask.BETTER, empty))
        check(f)
        assertNotNull(f.teams.first().score.grade)
    }

    @Test fun aroundMegaPinsirEveryTeamKeepsItAndItsMoves() {
        val f = finish(BuilderRequest(BuilderTask.AROUND, place(pinsir), "pinsir"))
        check(f)
        f.teams.forEach { t ->
            val s = t.slots[0]
            assertEquals("pinsir" to "pinsirite", s.speciesId to s.item)
            assertEquals(listOf("thrash", "quickattack"), s.moves.take(2))
            assertEquals(4, s.moves.filterNotNull().size)
        }
    }

    @Test fun aroundMegaCameruptIsSlow() {
        val f = finish(BuilderRequest(BuilderTask.AROUND, empty, "cameruptmega"))
        check(f)
        f.teams.forEach { t -> assertEquals("camerupt" to "cameruptite", t.slots.first { it.speciesId == "camerupt" }.let { it.speciesId to it.item }) }
        val first = f.teams.first()
        assertTrue("its best team sets Trick Room", pickPlan(brain.membersOf(first.slots)) in setOf(SpeedPlan.TRICK_ROOM, SpeedPlan.DUAL))
    }

    @Test fun aSurpriseHasBothHalvesOfItsPlan() {
        val base = MetaBrainFixture.usualTeam("farigiraf", "incineroar", "garchomp", "sinistcha", "kingambit", "sylveon")
        val s = surpriseTeam(brain, app.pokihelp.core.domain.brain.TeamSearch(brain), listOf(base), setOf("farigiraf"), null, emptySet()) {}!!
        assertEquals("farigiraf", s.team[0].speciesId)
        val plan = surprisePlan(brain, s.team, listOf(base))!!
        assertTrue(plan.turns.last(), "sweeps" in plan.turns.last())
        assertNull("the same team again is no surprise", surprisePlan(brain, s.team, listOf(s.team)))
        assertNull("a usual team has none", surprisePlan(brain, base, listOf(base)))
    }

    /** Owner rule: a combo move never takes the place of the only attack of one of a Pokémon's own types (Mega Pinsir's Body Slam for Bulldoze). */
    @Test fun aSurpriseKeepsEveryOwnTypeAttack() {
        val pin = TeamSlot("pinsir", ability = "hypercutter", item = "pinsirite", nature = app.pokihelp.core.domain.Nature.ADAMANT, sp = app.pokihelp.core.data.Stats(15, 32, 0, 0, 0, 19), moves = listOf("bodyslam", "closecombat", "lunge", "highhorsepower"))
        fun own(s: TeamSlot) = brain.member(s)!!.let { m -> m.coverage.map { app.pokihelp.core.domain.brain.AbilityEffects.typeAfterAbility(m.ability, it) }.filter { it in m.types }.toSet() }
        val bases = listOf(listOf(pin) + MetaBrainFixture.usualTeam("whimsicott", "rillaboom", "metagross", "hydreigon", "gholdengo"), MetaBrainFixture.usualTeam("farigiraf", "incineroar", "garchomp", "sinistcha", "kingambit", "sylveon"))
        for (base in bases) {
            val s = surpriseTeam(brain, app.pokihelp.core.domain.brain.TeamSearch(brain), listOf(base), setOf(base[0].speciesId!!), null, emptySet()) {} ?: continue
            for (x in s.team) base.firstOrNull { it.speciesId == x.speciesId }?.let { was -> assertTrue("${x.speciesId}: ${x.moves}", own(x).containsAll(own(was))) }
        }
    }

    @Test fun whatIsPickedStaysInItsPlace() {
        val picks = MetaBrainFixture.usualTeam("incineroar", "garchomp")
        val slots = listOf(pinsir, TeamSlot(), picks[0], picks[1].copy(locks = SlotLocks(item = true, nature = true, points = true)), TeamSlot(), TeamSlot())
        val f = finish(BuilderRequest(BuilderTask.AROUND, slots, "pinsir"))
        check(f, kept = 3)
        f.teams.forEach { t ->
            assertEquals("incineroar", t.slots[2].speciesId)
            assertEquals("garchomp", t.slots[3].speciesId)
            assertEquals(Triple(picks[1].item, picks[1].nature, picks[1].sp), t.slots[3].let { Triple(it.item, it.nature, it.sp) })
        }
    }

    @Test fun aFullTeamComesBackFinished() {
        val slots = listOf(pinsir) + MetaBrainFixture.usualTeam("incineroar", "farigiraf", "garchomp", "sinistcha", "kingambit")
        val f = finish(BuilderRequest(BuilderTask.AROUND, slots, "pinsir"))
        check(f, kept = 6)
        assertEquals(slots.map { it.speciesId }, f.teams.single().slots.map { it.speciesId })
    }

    @Test fun ownPokemonOnly() {
        val ids = listOf("incineroar", "farigiraf", "garchomp", "sinistcha", "kingambit", "sylveon", "dragonite", "pelipper")
        val b = MetaBrainFixture.newBrain(owned = ids.map { OwnedEntry(it) })
        for (r in listOf(BuilderRequest(BuilderTask.BETTER, empty, ownedOnly = true), BuilderRequest(BuilderTask.AROUND, place(pinsir), "pinsir", ownedOnly = true))) {
            val f = finish(r, b)
            check(f, b = b)
            f.teams.forEach { t -> assertTrue(t.slots.all { it.speciesId in ids || it.speciesId == "pinsir" }) }
        }
    }

    @Test fun tooFewOwnPokemonSaysSo() {
        val b = MetaBrainFixture.newBrain(owned = listOf(OwnedEntry("incineroar"), OwnedEntry("garchomp")))
        val f = finish(BuilderRequest(BuilderTask.BETTER, empty, ownedOnly = true), b)
        assertEquals(emptyList<FinishedTeam>(), f.teams)
        assertTrue(f.fewer!!, "2" in f.fewer!!)
    }

    @Test fun leftOutStaysOutAndTheStyleHolds() {
        val out = setOf("incineroar", "farigiraf")
        val f = finish(BuilderRequest(BuilderTask.BETTER, empty, style = BuilderStyle.TAILWIND, exclude = out))
        check(f)
        f.teams.forEach { t ->
            assertTrue(t.slots.none { it.speciesId in out })
            assertTrue(t.plays, "Tailwind" in t.plays)
        }
    }

    @Test fun theSameQuestionGivesTheSameTeams() {
        val r = BuilderRequest(BuilderTask.AROUND, place(pinsir), "pinsir", style = BuilderStyle.TAILWIND)
        val (one, two) = finish(r) to finish(r)
        assumeFalse("a run cut short by the clock may differ", one.timedOut || two.timedOut)
        assertEquals(one.teams.first().slots.map { it.speciesId }, two.teams.first().slots.map { it.speciesId })
    }
}
