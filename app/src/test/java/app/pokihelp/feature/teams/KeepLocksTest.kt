package app.pokihelp.feature.teams

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BuildAdvice
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.brainui.EditorBrainViewModel
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.STALE_FIX
import app.pokihelp.feature.teams.brainui.applyFix
import app.pokihelp.feature.teams.brainui.moveTarget
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.teams.weakness.applyFix as applyWeaknessFix
import app.pokihelp.feature.teams.page.AnalysisRunner
import app.pokihelp.releaseMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** Plan 2 Task 6: Keep locks on move places, saved with the team, and every tip, fix and "Use all" leaves them alone. */
@OptIn(ExperimentalCoroutinesApi::class)
class KeepLocksTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined) // real dispatching: DataStore resumes on its own threads
    @After fun tearDown() = releaseMain()

    private suspend fun ready(vm: TeamEditorViewModel) =
        (withTimeout(5_000) { vm.state.first { it !is TeamEditorScreenState.Loading } } as TeamEditorScreenState.Ready).ui

    private suspend fun editor(slot: TeamSlot): Pair<TeamsStore, TeamEditorViewModel> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A", listOf(slot) + List(5) { TeamSlot() })) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Unconfined)) { 10L }
        val vm = TeamEditorViewModel(data, store, saver, "a", work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))
        ready(vm)
        return store to vm
    }

    private val chomp = TeamSlot("garchomp", "roughskin", moves = listOf("earthquake", "dragonclaw", "rockslide", "protect"))

    @Test fun keepTogglesAndIsSaved() = runBlocking {
        val (store, vm) = editor(chomp)
        vm.onKeep(0, 2, true)
        assertEquals(setOf(2), ready(vm).team.slots[0].keep)
        withTimeout(5_000) { store.teams.first { it.teams.single().slots[0].keep == setOf(2) } }
        vm.onKeep(0, 2, false)
        assertEquals(emptySet<Int>(), ready(vm).team.slots[0].keep)
    }

    @Test fun emptyPlacesCantBeKept() = runBlocking {
        val (_, vm) = editor(chomp.copy(moves = listOf("earthquake", null, null, null)))
        vm.onKeep(0, 1, true)
        assertEquals(emptySet<Int>(), ready(vm).team.slots[0].keep)
        vm.onKeep(0, 0, true)
        assertEquals(setOf(0), ready(vm).team.slots[0].keep)
        vm.onMove(0, 0, null) // a kept move cleared drops its lock
        assertEquals(emptySet<Int>(), ready(vm).team.slots[0].keep)
    }

    @Test fun handPickedMoveKeepsItsLock() = assertEquals(setOf(0), keepAfterMove(setOf(0), 0, "rockslide"))

    /** Records the keep each buildFor call receives. */
    private class Fake(real: TeamBrain) : TeamBrain by real {
        private val inner = real
        @Volatile var lastKeep: Set<Int>? = null
        override fun buildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int>): BuildAdvice {
            lastKeep = keep
            return inner.buildFor(slots, slot, keep)
        }
    }

    @Test fun tipsPassTheKeptPlaces() = runBlocking {
        val fake = Fake(StubTeamBrain(BrainContext(data, true, emptyList(), emptyList())))
        val vm = EditorBrainViewModel(flowOf(fake), debounceMs = 0)
        val team = teamOf(TeamSlot(speciesId = "incineroar"), TeamSlot(speciesId = "garchomp")).slots
        vm.setSlots(team.mapIndexed { i, s -> if (i == 0) s.copy(keep = setOf(1, 3)) else s })
        withTimeout(5_000) { vm.tips(0).first { it is Load.Ready } }
        assertEquals(setOf(1, 3), fake.lastKeep)
    }

    @Test fun staleAdviceCantOverwriteAKeptMove() { // a tip or fix made before the Keep tap still aims at the place
        val kept = chomp.copy(keep = setOf(2))
        val slots = listOf(kept) + List(5) { TeamSlot() }
        val fix = Fix.AddMove(0, "stoneedge", 2, Reason("fix", "Garchomp learns Stone Edge"))
        assertNull(moveTarget(kept, "stoneedge", 2))
        assertEquals(STALE_FIX, applyFix(fix, slots, data, object : TeamEditorActions {}))
        assertNull(applyWeaknessFix(data, Team("a", "A", slots), fix))
        // Control: an unkept place still takes it.
        assertEquals(1, moveTarget(kept, "stoneedge", 1))
        assertNotNull(applyWeaknessFix(data, Team("a", "A", slots), fix.copy(replaceIndex = 1)))
    }

    @Test fun useAllGetsTheSlotsLocks() = assertTrue(Regex("""useAll\([^)]*keep\s*=\s*(slot|now)\.keep""").containsMatchIn(File("src/main/java/app/pokihelp/feature/teams/brainui/SlotTipsCard.kt").readText()))

    // Carry-over from plan 1 Task 3's review: the checklist's and the weakness view's teach fixes skip kept places too.

    /** Four attacks each, no Protect and no Fake Out: the checklist offers teach fixes that replace a move. */
    private val attackers = six(
        mon("garchomp", "earthquake", "dragonclaw", "rockslide", "stoneedge"),
        mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "lowkick"),
        mon("incineroar", "flareblitz", "knockoff", "darkestlariat", "uturn"),
        mon("pelipper", "hurricane", "weatherball", "hydropump", "uturn"),
    )

    private fun lockedAt(team: List<TeamSlot>, fixes: List<Fix.AddMove>) =
        team.mapIndexed { i, s -> s.copy(keep = fixes.filter { it.slot == i }.mapNotNullTo(HashSet()) { it.replaceIndex }) }

    private fun assertNoneTargetsKept(team: List<TeamSlot>, fixes: List<Fix.AddMove>) =
        fixes.forEach { f -> assertTrue("$f targets a kept place", f.replaceIndex == null || f.replaceIndex !in team[f.slot].keep) }

    @Test fun checklistFixesSkipKeptPlaces() {
        val b = BrainFixtures.brain()
        fun fixes(team: List<TeamSlot>) = b.checklist(team).flatMap { it.fixes }.filterIsInstance<Fix.AddMove>()
        val before = fixes(attackers).filter { it.replaceIndex != null }
        assertTrue("the checklist teaches moves here", before.isNotEmpty())
        val locked = lockedAt(attackers, before)
        assertNoneTargetsKept(locked, fixes(locked))
        // Every place kept: no teach fix for those members at all.
        val all = attackers.map { if (it.speciesId == null) it else it.copy(keep = setOf(0, 1, 2, 3)) }
        assertTrue(fixes(all).isEmpty())
    }

    @Test fun weaknessFixesSkipKeptPlaces() {
        val b = BrainFixtures.brain()
        val type = "Ground"
        fun fixes(team: List<TeamSlot>) = b.weakness(team, type).fixes.moves
        val before = fixes(attackers).filter { it.replaceIndex != null }
        assertTrue("the weakness view teaches moves here", before.isNotEmpty())
        val locked = lockedAt(attackers, before)
        assertNoneTargetsKept(locked, fixes(locked))
        val all = attackers.map { if (it.speciesId == null) it else it.copy(keep = setOf(0, 1, 2, 3)) }
        assertTrue(fixes(all).isEmpty())
    }
}
