package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Play it as": the anchor's set, partners and place in battle follow the role; Auto changes nothing. */
class PlayItAsTest {
    private val anchors = listOf("kingambit", "dragapult", "cameruptmega", "pelipper")

    private fun brains() = listOf("bundled" to MetaBrainFixture.newBrain()) + if (LiveBrainFixture.present) listOf("live" to LiveBrainFixture.newBrain()) else emptyList()

    private fun show(label: String, t: BestTeam) {
        println("== $label: ${"%.1f".format(t.score.total)} ${t.score.grade} out=${t.timedOut}")
        t.slots.forEach { s -> println("==    ${s.speciesId} @${s.item} ${s.ability} ${s.nature} ${s.sp.hp}/${s.sp.atk}/${s.sp.def}/${s.sp.spa}/${s.sp.spd}/${s.sp.spe}: ${s.moves.joinToString(", ")}") }
        t.plan?.let { p -> println("==    ${p.winCondition}"); (p.leads.take(1) + listOfNotNull(p.back)).forEach { println("==    ${it.names}: ${it.why}") } }
    }

    private fun check(label: String, b: DefaultTeamBrain, t: BestTeam) {
        val ms = b.membersOf(t.slots)
        assertEquals(label, 6, ms.size)
        assertEquals("$label: a job too many members do", 0, crowdedJobs(ms.map(::limitedJobs), listOf(limitedJobs(ms[0]))))
        assertEquals("$label: one Mega", 1, ms.count { it.isMega })
        val items = t.slots.mapNotNull { it.item }
        assertEquals("$label: Item Clause", 6, items.toSet().size)
        for (s in t.slots) assertEquals("$label: ${s.speciesId}", emptyList<String>(), setProblems(data, s, speedPlan(ms)))
        assertEquals("$label: the shown score is the full one", b.score(t.slots).total, t.score.total, 1e-9)
    }

    @Test fun autoGivesTheSameTeams() {
        for (a in listOf("kingambit", "pelipper")) {
            // Budgets far past what the search needs, so the clock decides nothing.
            val o = BestSixOptions(ownedOnly = false, anchor = a, budgetMs = 60_000)
            val x = MetaBrainFixture.newBrain().bestSix(o)
            val y = MetaBrainFixture.newBrain().bestSix(o.copy(anchorRole = AnchorRole.AUTO))
            assertEquals(x.slots, y.slots)
            assertNull(y.plan)
            // Auto adds nothing to any team, so it cannot turn the search.
            val b = MetaBrainFixture.newBrain()
            assertEquals(0.0, roleValue(b, b.membersOf(y.slots), a, AnchorRole.AUTO, true), 0.0)
        }
    }

    @Test fun everyRoleGivesALegalTeamThatPlaysIt() = brains().forEach { (name, b) ->
        for (a in anchors) for (role in AnchorRole.entries) {
            val t = b.bestSix(BestSixOptions(ownedOnly = false, anchor = a, anchorRole = role))
            val label = "$name $a ${role.label}"
            show(label, t)
            check(label, b, t)
            if (role == AnchorRole.AUTO) continue
            val plan = t.plan
            assertNotNull(label, plan)
            val ms = b.membersOf(t.slots)
            if (role == AnchorRole.SWEEP) {
                assertTrue("$label: in the back", 0 in plan!!.back!!.slots && plan.leads.none { 0 in it.slots })
            }
            if (role == AnchorRole.LEAD) {
                assertTrue("$label: in the lead", plan!!.leads.all { 0 in it.slots })
                val beside = ms[plan.leads.first().slots.first { it != 0 }]
                assertTrue("$label: ${beside.name} opens for it", beside.roles.any { it in setOf(Role.FAKE_OUT, Role.TAILWIND, Role.TRICK_ROOM, Role.SPEED_DROP) })
            }
            if (role == AnchorRole.SUPPORT) assertTrue("$label: attackers beside it", ms.drop(1).count { !it.support } >= 3)
        }
    }

    @Test fun aRoleKeepsItsTeamLegalWhenTheTimeRunsOut() {
        val b = MetaBrainFixture.newBrain()
        for (a in anchors) for (role in AnchorRole.entries.drop(1)) {
            val t = b.bestSix(BestSixOptions(ownedOnly = false, anchor = a, anchorRole = role, budgetMs = 0))
            check("$a ${role.label}, no time", b, t)
        }
    }

    @Test fun theSetFollowsTheRole() {
        val b = MetaBrainFixture.newBrain()
        val sweep = anchorRoleSet(b, "kingambit", AnchorRole.SWEEP)!!
        assertTrue(sweep.moves.toString(), "swordsdance" in sweep.moves && "kowtowcleave" in sweep.moves && "suckerpunch" in sweep.moves)
        assertTrue("swordsdance" !in anchorRoleSet(b, "kingambit", AnchorRole.LEAD)!!.moves)
        val support = anchorRoleSet(b, "pelipper", AnchorRole.SUPPORT)!!
        assertEquals(setOf("tailwind", "wideguard"), support.moves.take(2).toSet())
        assertTrue("tailwind" !in anchorRoleSet(b, "pelipper", AnchorRole.SWEEP)!!.moves)
        assertEquals("cameruptite", anchorRoleSet(b, "cameruptmega", AnchorRole.SUPPORT)!!.item)
        assertNull(anchorRoleSet(b, "kingambit", AnchorRole.AUTO))
    }

    @Test fun aRoleThatDoesNotSuitWarns() {
        val b = MetaBrainFixture.newBrain()
        assertEquals("Kingambit has no support moves", roleWarning(b, "kingambit", AnchorRole.SUPPORT))
        assertNull(roleWarning(b, "kingambit", AnchorRole.SWEEP))
        assertTrue(roleWarning(b, "whimsicott", AnchorRole.SWEEP)!!.contains("rarely as a sweeper"))
        assertTrue(roleWarning(b, "cameruptmega", AnchorRole.LEAD)!!.contains("slow"))
        for (id in listOf("whimsicott", "kingambit", "pelipper")) assertNull(roleWarning(b, id, AnchorRole.AUTO))
        // Sweep late on a pure support still gives a legal team.
        val t = b.bestSix(BestSixOptions(ownedOnly = false, anchor = "whimsicott", anchorRole = AnchorRole.SWEEP))
        show("whimsicott sweeps", t)
        check("whimsicott sweeps", b, t)
    }

    @Test fun stepByStepUsesTheRole() {
        val g = GuidedBuild(MetaBrainFixture.newBrain())
        val slot = g.anchorSlot("kingambit", AnchorRole.SWEEP)!!
        assertTrue("swordsdance" in slot.moves)
        val team = g.autoRest(listOf(slot), AnchorRole.SWEEP)!!
        assertEquals(slot, team[0])
        assertEquals(6, team.count { it.speciesId != null })
        assertTrue(g.picks(listOf(slot), GuidedLane.SUPPORT, role = AnchorRole.SWEEP).isNotEmpty())
    }
}
