package app.pokihelp.feature.builder

import kotlinx.serialization.json.Json
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.feature.teams.brainui.GuidedDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What is kept of a team being built, and how the old Step by step's draft opens. */
class BuildDraftTest {
    private val data get() = MetaBrainFixture.brain.data
    private fun six(vararg s: TeamSlot) = s.toList() + List(TEAM_SIZE - s.size) { TeamSlot() }
    private val pinsir = TeamSlot("pinsir", item = "pinsirite", moves = listOf("thrash", "quickattack", null, null), keep = setOf(0, 1), locks = SlotLocks(pokemon = true, item = true))
    private val partner get() = MetaBrainFixture.usualTeam("incineroar").single()

    /** As the old Step by step wrote it. */
    private fun oldText(d: GuidedDraft) = Json.encodeToString(GuidedDraft.serializer(), d)

    @Test fun aDraftComesBackWhole() {
        val d = BuildDraft("pinsirmega", six(pinsir, partner), BuildStep.STOPS, BuildStep.GAPS, BuilderStyle.TAILWIND, setOf("garchomp"))
        assertEquals(d, decodeBuildDraft(encodeBuildDraft(d), null, data))
    }

    @Test fun theOldDraftOpensWithTheSameTeamOnTheNearestStep() {
        val near = mapOf(GuidedStep.ANCHOR to BuildStep.SET, GuidedStep.COVERS to BuildStep.SET, GuidedStep.WEAK to BuildStep.HELP, GuidedStep.MODE to BuildStep.SUPPORT, GuidedStep.FILL to BuildStep.GAPS)
        assertEquals(GuidedStep.entries.toSet(), near.keys)
        for ((old, new) in near) {
            val d = decodeBuildDraft(null, oldText(GuidedDraft("pinsirmega", step = old, reached = old, team = six(pinsir, partner))), data)!!
            assertEquals(new, d.step)
            assertEquals(six(pinsir, partner), d.slots)
            assertEquals("pinsirmega", d.main)
        }
        val full = MetaBrainFixture.usualTeam("incineroar", "farigiraf", "garchomp", "sinistcha", "kingambit")
        assertEquals(BuildStep.FINISH, decodeBuildDraft("", oldText(GuidedDraft("pinsirmega", complete = true, team = listOf(pinsir) + full)), data)!!.step)
    }

    @Test fun theNewDraftWinsOverTheOldOne() {
        val new = encodeBuildDraft(BuildDraft("cameruptmega", six(TeamSlot("camerupt", item = "cameruptite"))))
        assertEquals("cameruptmega", decodeBuildDraft(new, oldText(GuidedDraft("pinsirmega")), data)?.main)
    }

    @Test fun whatTheGameNoLongerHasGoesWithItsLock() {
        val d = BuildDraft("pinsirmega", six(pinsir.copy(item = "gone", moves = listOf("gone", "quickattack", null, null)), TeamSlot("nobody"))).cleaned(data)!!
        assertNull(d.slots[0].item)
        assertEquals(setOf(1), d.slots[0].keep)
        assertEquals(SlotLocks(pokemon = true), d.slots[0].locks)
        assertEquals(TeamSlot(), d.slots[1])
        assertNull(BuildDraft("nobody").cleaned(data))
        assertNull(decodeBuildDraft("not a draft", null, data))
        assertNull(decodeBuildDraft(null, null, data))
    }
}
