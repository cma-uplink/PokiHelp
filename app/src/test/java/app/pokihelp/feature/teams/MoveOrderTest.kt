package app.pokihelp.feature.teams

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.feature.teams.page.AnalysisRunner
import app.pokihelp.releaseMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Owner, 0.39: a Pokémon's chosen moves can be put in the player's own order; locks go with their moves, empty places stay last. */
@OptIn(ExperimentalCoroutinesApi::class)
class MoveOrderTest {
    private val chomp = TeamSlot("garchomp", "roughskin", moves = listOf("earthquake", "dragonclaw", "rockslide", "protect"))

    @Test fun aMoveGoesWhereTheOtherWasAndTheRestShiftByOne() {
        assertEquals(listOf("dragonclaw", "rockslide", "earthquake", "protect"), slotWithMovesReordered(chomp, 0, 2).moves)
        assertEquals(listOf("protect", "earthquake", "dragonclaw", "rockslide"), slotWithMovesReordered(chomp, 3, 0).moves)
        assertEquals(listOf("earthquake", "rockslide", "dragonclaw", "protect"), slotWithMovesReordered(chomp, 1, 2).moves)
        assertEquals(chomp, slotWithMovesReordered(chomp, 2, 2)) // dropped where it was: nothing changes
    }

    @Test fun emptyPlacesStayLastAndNeverMove() {
        val holes = chomp.copy(moves = listOf("earthquake", null, "rockslide", "protect"))
        // The empty place in the middle closes up; the chosen moves come first.
        assertEquals(listOf("rockslide", "protect", "earthquake", null), slotWithMovesReordered(holes, 0, 3).moves)
        // Onto an empty place: as far as the last chosen move.
        assertEquals(listOf("rockslide", "protect", "earthquake", null), slotWithMovesReordered(holes, 0, 1).moves)
        // An empty place can't be picked up.
        assertEquals(holes, slotWithMovesReordered(holes, 1, 0))
        val two = chomp.copy(moves = listOf("earthquake", "protect", null, null))
        assertEquals(listOf("protect", "earthquake", null, null), slotWithMovesReordered(two, 1, 0).moves)
    }

    @Test fun locksTravelWithTheirMoves() {
        val kept = chomp.copy(keep = setOf(0, 3)) // Earthquake and Protect
        val moved = slotWithMovesReordered(kept, 0, 2)
        assertEquals(listOf("dragonclaw", "rockslide", "earthquake", "protect"), moved.moves)
        assertEquals(setOf(2, 3), moved.keep)
        assertEquals(setOf(0, 1), slotWithMovesReordered(kept, 3, 0).keep) // Protect first, Earthquake second
        val holes = chomp.copy(moves = listOf("earthquake", null, "rockslide", null), keep = setOf(2))
        assertEquals(setOf(0), slotWithMovesReordered(holes, 2, 0).keep)
    }

    // -- the editor: one undo step, saved, and the export follows the new order

    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private suspend fun ready(vm: TeamEditorViewModel) =
        (withTimeout(5_000) { vm.state.first { it !is TeamEditorScreenState.Loading } } as TeamEditorScreenState.Ready).ui

    @Test fun theEditorSavesTheNewOrderAsOneUndoStep() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A", listOf(chomp.copy(keep = setOf(0))) + List(5) { TeamSlot() })) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Unconfined)) { 10L }
        val vm = TeamEditorViewModel(data, store, saver, "a", work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))
        ready(vm)
        vm.onMoveOrder(0, 0, 3)
        val now = ready(vm).team.slots[0]
        assertEquals(listOf("dragonclaw", "rockslide", "protect", "earthquake"), now.moves)
        assertEquals(setOf(3), now.keep)
        withTimeout(5_000) { store.teams.first { it.teams.single().slots[0].moves == now.moves } }
        // Showdown text (export, share, copy) reads the slot's list, so it follows.
        val text = formatShowdownSet(now, data)
        assertTrue(text, text.indexOf("Protect") < text.indexOf("Earthquake"))
        vm.onUndo()
        assertEquals(chomp.moves, ready(vm).team.slots[0].moves)
        assertEquals(setOf(0), ready(vm).team.slots[0].keep)
    }
}
