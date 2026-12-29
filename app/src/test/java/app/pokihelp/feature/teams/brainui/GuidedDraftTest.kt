package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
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

    private fun vm(anchor: String? = null, brains: MutableStateFlow<TeamBrain> = MutableStateFlow(brain)) =
        GuidedBuildViewModel(brains, TeamsStore(MemoryPrefsStore()), anchor, newId = { "new" }, drafts = drafts).also { made += it }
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
