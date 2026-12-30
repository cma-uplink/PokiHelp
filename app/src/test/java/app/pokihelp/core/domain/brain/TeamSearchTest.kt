package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** TeamSearch's contract: format rules, constraints, the evaluator as a parameter, determinism, plan coherence and the honest note. */
class TeamSearchTest {
    private val brain = MetaBrainFixture.brain
    private val search = TeamSearch(brain)
    private val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    /** The count of teams ends these searches, never the clock: the first one runs on a cold JVM. */
    private val small = SearchTuning(maxEvals = 2500, budgetMs = 120_000)

    private fun assertLegal(slots: List<TeamSlot>) {
        assertEquals(6, slots.count { it.speciesId != null })
        val nums = slots.map { data.speciesById.getValue(it.speciesId!!).num }
        assertEquals("Species Clause: $slots", nums.distinct(), nums)
        val items = slots.mapNotNull { it.item }
        assertEquals("Item Clause: $items", items.distinct(), items)
        assertTrue("one Mega at most: $slots", brain.membersOf(slots).count { it.isMega } <= 1)
        assertTrue("one Mega Stone at most", slots.count { it.item in stones } <= 1)
    }

    @Test fun anchorIsInEveryTeamAndEveryTeamIsLegal() {
        val r = search.run(SearchConstraints(anchors = listOf("charizardmegay")), small)
        assertTrue(r.teams.isNotEmpty())
        for (t in r.teams) {
            assertLegal(t.slots)
            val zard = t.slots.first { it.speciesId == "charizard" }
            assertEquals("the Mega anchor holds its stone", "charizarditey", zard.item)
            assertNotNull(t.eval.grade)
            assertEquals(brain.score(t.slots).total, t.eval.score, 1e-6)
        }
        assertTrue("best first", r.teams.zipWithNext().all { (a, b) -> a.eval.score >= b.eval.score })
    }

    @Test fun sameInputsGiveTheSameTeams() {
        val c = SearchConstraints(anchors = listOf("farigiraf"))
        val a = TeamSearch(brain).run(c, small)
        val b = TeamSearch(brain).run(c, small)
        assertEquals(a.teams.map { it.slots }, b.teams.map { it.slots })
        assertEquals(a.evaluated, b.evaluated)
    }

    @Test fun theEvaluatorDecides() {
        // A scoring function that only likes Pelipper: the search must find it, so nothing about today's weights is hard-wired.
        val likesPelipper = TeamEvaluator { ms, _ -> val v = if (ms.any { it.id == "pelipper" }) 90.0 else 10.0; TeamEval(v, gradeOf(v, ms.size, null)) }
        val r = TeamSearch(brain, likesPelipper).run(SearchConstraints(anchors = listOf("kingambit")), small)
        assertTrue(r.best!!.slots.toString(), r.best!!.slots.any { it.speciesId == "pelipper" })
        assertEquals(90.0, r.best!!.eval.score, 1e-9)
    }

    @Test fun excludeAndOnlyHold() {
        val r = search.run(SearchConstraints(anchors = listOf("garchomp"), exclude = setOf("incineroar", "rillaboom")), small)
        assertTrue(r.teams.all { t -> t.slots.none { it.speciesId in setOf("incineroar", "rillaboom") } })
        val only = setOf("garchomp", "incineroar", "rillaboom", "whimsicott", "sneasler", "kingambit", "farigiraf", "gholdengo", "pelipper", "basculegion")
        val o = search.run(SearchConstraints(anchors = listOf("garchomp"), only = only), small)
        assertTrue(o.teams.isNotEmpty())
        assertTrue(o.teams.all { t -> t.slots.all { it.speciesId in only } })
    }

    @Test fun trickRoomTeamsHaveASetterAndNoFastAttackers() {
        val r = search.run(SearchConstraints(anchors = listOf("kingambit"), styles = setOf(TeamStyle.TRICK_ROOM)), small)
        assertTrue(r.teams.isNotEmpty())
        for (t in r.teams) {
            val ms = brain.membersOf(t.slots)
            assertTrue(t.slots.toString(), ms.any { Role.TRICK_ROOM in it.roles })
            assertTrue(t.slots.toString(), ms.none { Role.TAILWIND in it.roles })
            assertTrue(t.slots.toString(), ms.none { Role.TRICK_ROOM !in it.roles && it.planSpeed >= TRICK_ROOM_TOO_FAST })
            assertEquals(SpeedPlan.TRICK_ROOM, speedPlan(ms))
        }
    }

    @Test fun teamsDoNotWasteSlotsOnDuplicateJobs() {
        for (anchor in listOf("incineroar", "whimsicott", "farigiraf")) {
            val r = search.run(SearchConstraints(anchors = listOf(anchor)), small)
            for (t in r.teams) {
                val ms = brain.membersOf(t.slots)
                assertTrue("$anchor Fake Out users: ${t.slots}", ms.count { Role.FAKE_OUT in it.roles } <= 1)
                assertTrue("$anchor weather setters: ${t.slots}", ms.count { FIELD_SETTER_ABILITIES[it.ability]?.weather == true } <= 1)
                assertTrue("$anchor redirection: ${t.slots}", ms.count { Role.REDIRECTION in it.roles } <= 1)
                assertTrue("$anchor attackers: ${jobsLine(data, t.slots)}", ms.count { Job.ATTACKER in jobsOf(it) } >= 3)
            }
        }
    }

    @Test fun lockedMembersKeepTheirSets() {
        val owner = ImproveOwnerTeamTest.ownerTeam
        val r = search.run(SearchConstraints(locked = listOf(owner[0], owner[3])), small)
        for (t in r.teams) {
            assertTrue(t.slots.contains(owner[0]))
            assertTrue(t.slots.contains(owner[3]))
            assertLegal(t.slots)
        }
    }

    @Test fun aStartTeamChangesAtMostMaxSwapsMembers() {
        val owner = ImproveOwnerTeamTest.ownerTeam
        val r = search.run(SearchConstraints(start = owner, locked = listOf(owner[0], owner[3]), maxSwaps = 2), small)
        val best = r.best!!
        val ownerIds = owner.map { it.speciesId }.toSet()
        assertTrue(best.slots.toString(), best.slots.count { it.speciesId !in ownerIds } <= 2)
        assertTrue("improves on ${brain.score(owner).total}: ${best.eval.score}", best.eval.score > brain.score(owner).total + 0.5)
        assertTrue(best.slots.contains(owner[0]) && best.slots.contains(owner[3]))
    }

    @Test fun aWeakAnchorGetsAnHonestNote() {
        val r = search.run(SearchConstraints(anchors = listOf(WEAK_ANCHOR)), small)
        val best = r.best!!
        // Today's score lets five strong partners lift any anchor to A, so the note may come from the carried gap instead of the grade.
        assertTrue("${best.eval.score} strength ${r.anchorStrength}", best.eval.score < Grade.A.min || r.anchorStrength!! < CARRIED_STRENGTH)
        val note = r.note
        assertNotNull(note)
        assertTrue(note, note!!.startsWith("Best found with "))
        assertTrue(note, "limits every team" in note || "the partners carry it" in note)
        assertTrue("names a foe it loses to: $note", brain.threats.any { "their ${it.name}" in note })
    }

    @Test fun anUnreachableTargetGetsTheLimitNote() {
        // A score capped at 70 can't reach A whatever the team: the note gives the best grade found and what limits every team.
        val plain = scorerEvaluator(brain.scorer)
        val capped = TeamEvaluator { ms, explain -> plain.eval(ms, explain).let { e -> minOf(e.score, 70.0).let { v -> TeamEval(v, gradeOf(v, ms.size, null), e.reasons) } } }
        val r = TeamSearch(brain, capped).run(SearchConstraints(anchors = listOf("kingambit")), small)
        val note = r.note
        assertNotNull(note)
        assertTrue(note, note!!.startsWith("Best found with Kingambit: B (70.0) — "))
        assertTrue(note, note.endsWith(" limits every team"))
    }

    @Test fun aStrongAnchorHasNoNote() {
        val r = search.run(SearchConstraints(anchors = listOf("incineroar")))
        assertTrue(r.best!!.eval.score >= Grade.A.min)
        assertNull(r.note)
    }

    @Test fun rankSlotRanksPartnersForOneEmptySlot() {
        val owner = ImproveOwnerTeamTest.ownerTeam
        val team = owner.toMutableList().also { it[5] = TeamSlot() }
        val picks = search.rankSlot(team, 5, limit = 5)
        assertEquals(5, picks.size)
        assertTrue(picks.zipWithNext().all { (a, b) -> a.second.score >= b.second.score })
        val ids = team.mapNotNull { it.speciesId }.toSet()
        assertFalse(picks.any { it.first.speciesId in ids })
        for ((s, e) in picks) assertEquals(brain.score(team.toMutableList().also { it[5] = s }).total, e.score, 1e-6)
    }

    @Test fun progressRisesToOne() {
        val seen = ArrayList<Float>()
        search.run(SearchConstraints(anchors = listOf("garchomp")), small) { seen += it }
        assertTrue(seen.toString(), seen.size >= 4)
        assertTrue(seen.toString(), seen.zipWithNext().all { (a, b) -> b >= a - 1e-6f })
        assertEquals(1f, seen.last(), 1e-4f)
    }

    companion object {
        /** A legal but weak anchor: low stats, no job the meta needs. */
        const val WEAK_ANCHOR = "watchog"
    }
}
