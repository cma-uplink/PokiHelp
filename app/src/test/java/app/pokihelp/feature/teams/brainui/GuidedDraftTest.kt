package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Step by step keeps its draft: leaving the page, the end of the process and new game data take nothing away that still exists. */
@OptIn(ExperimentalCoroutinesApi::class)
class GuidedDraftTest {
    private val brain by lazy { MetaBrainFixture.brain }
    private val data by lazy { brain.data }
    private var kept: String? = null
    private val drafts by lazy { GuidedDrafts({ decodeDraft(kept, data) }) { d -> kept = d?.let(::encodeDraft) } }
    private val made = mutableListOf<GuidedBuildViewModel>()

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() { made.forEach { it.viewModelScope.cancel() }; Thread.sleep(50); releaseMain() }

    private fun vm(anchor: String? = null, brains: MutableStateFlow<TeamBrain> = MutableStateFlow(brain), saved: SavedStateHandle? = null) =
        GuidedBuildViewModel(brains, TeamsStore(MemoryPrefsStore()), anchor, newId = { "new" }, drafts = drafts, saved = saved).also { made += it }
    private suspend fun GuidedBuildViewModel.ready() = withTimeout(60_000) { ui.first { !it.loading && it.progress == null && it.team[0].speciesId != null } }

    /** Garchomp on step 3 with one partner. */
    private suspend fun started(): GuidedBuildViewModel {
        val vm = vm("garchomp")
        vm.ready(); vm.next(); vm.ready(); vm.next()
        vm.add(vm.ready().content.lanes.flatMap { it.picks }.first())
        return vm
    }

    @Test fun theDraftComesBackOnTheSameStep() = runBlocking {
        val before = started().ui.value
        for (page in listOf(vm(), vm("garchomp"))) {
            val again = page.ready()
            assertEquals(GuidedStep.WEAK, again.step)
            assertEquals(before.team, again.team)
            assertEquals("garchomp", again.anchorId)
        }
        // Another Pokémon starts its own, and the draft is only replaced by a change there.
        assertEquals(GuidedStep.ANCHOR, vm("kingambit").ready().step)
        assertEquals("garchomp", decodeDraft(kept, data)?.anchorId)
    }

    @Test fun backGoesOneStepAndLeavesFromTheFirst() = runBlocking {
        val vm = started()
        assertTrue(vm.back())
        assertEquals(GuidedStep.COVERS, vm.ui.value.step)
        assertTrue(vm.back())
        assertFalse(vm.back())
        assertEquals("the partner stays", 2, vm.ui.value.filled)
        vm.goTo(GuidedStep.WEAK)
        assertEquals("a reached step opens again", GuidedStep.WEAK, vm.ui.value.step)
        vm.goTo(GuidedStep.FILL)
        assertEquals("one ahead does not", GuidedStep.WEAK, vm.ui.value.step)
    }

    @Test fun newGameDataKeepsTheTeam() = runBlocking {
        val brains = MutableStateFlow<TeamBrain>(brain)
        started()
        val vm = vm(brains = brains)
        val before = vm.ready()
        brains.value = MetaBrainFixture.newBrain()
        val after = vm.ready()
        assertEquals(before.team, after.team)
        assertEquals(before.step, after.step)
    }

    @Test fun twoQuickRolesKeepThePartners() = runBlocking {
        val vm = started()
        val partner = vm.ui.value.team[1]
        vm.setRole(AnchorRole.SWEEP)
        vm.setRole(AnchorRole.LEAD) // before the first one's set is there
        assertEquals("the partner is on screen all the time", partner.speciesId, vm.ui.value.team[1].speciesId)
        val after = vm.ready()
        assertEquals(AnchorRole.LEAD, after.role)
        assertEquals(partner.speciesId, after.team[1].speciesId)
        assertEquals(partner.speciesId, decodeDraft(kept, data)?.team?.get(1)?.speciesId)
    }

    @Test fun newGameDataWhileTheSetIsWorkedOutStartsItAgain() = runBlocking {
        val brains = MutableStateFlow<TeamBrain>(brain)
        started()
        val vm = vm(brains = brains)
        val partner = vm.ready().team[1].speciesId
        vm.setRole(AnchorRole.SUPPORT)
        brains.value = MetaBrainFixture.newBrain()
        val after = vm.ready()
        assertEquals("garchomp", after.team[0].speciesId)
        assertEquals(partner, after.team[1].speciesId)
        assertEquals(AnchorRole.SUPPORT, after.role)
        assertTrue("Next is open", guidedBar(after).all { it.blocked == null })
    }

    @Test fun aChangedPokemonComesBackAfterTheEndOfTheProcess() = runBlocking {
        val saved = SavedStateHandle()
        val vm = vm("kingambit", saved = saved)
        vm.ready(); vm.startOver(); vm.setAnchor("garchomp"); vm.ready(); vm.next()
        val before = vm.ready()
        val again = vm("kingambit", saved = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })).ready()
        assertEquals("garchomp", again.anchorId)
        assertEquals(before.team, again.team)
        assertEquals(GuidedStep.COVERS, again.step)
        // Started over and nothing chosen yet: the choice is open again, not the Pokémon the page was opened with.
        vm.startOver()
        val open = vm("kingambit", saved = saved)
        withTimeout(5_000) { open.ui.first { !it.loading } }
        assertNull(open.ui.value.anchorId)
    }

    @Test fun editingTheAnchorsSetKeepsThePartners() = runBlocking {
        val vm = started()
        while (vm.back()) Unit
        val before = vm.ready()
        val edits = AnchorEdits(data, "x", { vm.ui.value.team }, vm::setsEdited)
        edits.onNature(0, Nature.QUIET)
        edits.onSp(0, Stat.HP, 1); edits.onSp(0, Stat.HP, 0) // the points are all spent: only down
        edits.onMove(0, 3, "stealthrock")
        edits.onNature(1, Nature.QUIET) // only the first one is edited here
        val slot = vm.ready().team[0]
        assertEquals(Nature.QUIET, slot.nature)
        assertEquals(0, slot.sp[Stat.HP])
        assertEquals("stealthrock", slot.moves[3])
        assertEquals(before.team.drop(1), vm.ui.value.team.drop(1))
        assertEquals("the draft has it", vm.ui.value.team, decodeDraft(kept, data)?.team)
        // An item that a partner holds moves over in one step.
        val taken = before.team[1].item
        edits.onReplaceTeam(app.pokihelp.core.data.Team("", "", vm.ui.value.team.mapIndexed { i, s -> if (i == 0) s.copy(item = taken) else if (i == 1) s.copy(item = null) else s }))
        assertEquals(listOf(taken, null), vm.ui.value.team.take(2).map { it.item })
        // Another Pokémon never comes in this way.
        edits.onApplySlot(0, TeamSlot("pelipper"))
        assertEquals("garchomp", vm.ui.value.team[0].speciesId)
        while (edits.canUndo.value) edits.onUndo()
        assertEquals("undo goes all the way back", before.team, vm.ready().team)
    }

    @Test fun aMegaStoneChangesTheAnchorsForm() = runBlocking {
        val vm = vm("cameruptmega")
        val before = vm.ready()
        val stone = before.team[0].item
        assertEquals("camerupt", before.team[0].speciesId)
        val edits = AnchorEdits(data, "x", { vm.ui.value.team }, vm::setsEdited)
        edits.onItem(0, null)
        assertEquals("without the stone it is the plain one", "camerupt", vm.ready().anchorId)
        assertEquals("the draft too", "camerupt", decodeDraft(kept, data)?.anchorId)
        edits.onItem(0, stone)
        assertEquals("cameruptmega", vm.ready().anchorId)
        // The role stays when only the form changes.
        assertEquals(before.role, vm.ui.value.role)
    }

    @Test fun anEditedSetComesBackWithItsRole() = runBlocking {
        val vm = vm("garchomp")
        val role = vm.ready().role
        AnchorEdits(data, "x", { vm.ui.value.team }, vm::setsEdited).onNature(0, Nature.QUIET)
        val mine = vm.ready().team[0]
        vm.setRole(AnchorRole.LEAD)
        assertTrue(vm.ready().team[0] != mine)
        vm.setRole(role)
        assertEquals(mine, vm.ready().team[0])
    }

    @Test fun startOverAndSavingForgetTheDraft() = runBlocking {
        val vm = started()
        vm.startOver()
        assertNull(kept)
        assertNull(vm.ui.value.anchorId)
        val full = started()
        full.autoRest()
        withTimeout(120_000) { full.ui.first { it.complete && !it.loading } }
        assertTrue(kept != null)
        var opened: String? = null
        full.save { opened = it }
        withTimeout(5_000) { full.ui.first { it.savedId != null } }
        assertEquals("new", opened)
        assertNull(kept)
    }

    @Test fun whatTheDataNoLongerHasIsDropped() {
        val six = listOf(TeamSlot("garchomp", item = "goneitem", moves = listOf("earthquake", "gonemove", null, null)), TeamSlot("gonemon")) + List(4) { TeamSlot("pelipper") }
        val clean = GuidedDraft("garchomp", complete = true, step = GuidedStep.FILL, team = six).cleaned(data)!!
        assertNull(clean.team[0].item)
        assertEquals(listOf("earthquake", null, null, null), clean.team[0].moves)
        assertNull(clean.team[1].speciesId)
        assertFalse("a place is empty again", clean.complete)
        assertEquals(GuidedStep.FILL, clean.reached)
        assertNull(GuidedDraft("gonemon").cleaned(data))
        assertNull(decodeDraft("not json", data))
        assertNull(decodeDraft(null, data))
    }
}
