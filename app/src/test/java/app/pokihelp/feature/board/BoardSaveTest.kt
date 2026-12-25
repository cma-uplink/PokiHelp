package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.Side
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Board is kept between visits: what is saved comes back, and what the data no longer has is dropped, never a crash. */
class BoardSaveTest {
    private val data = RealData.data

    private fun mon(species: String, ability: String, moves: List<String>, move: String? = null) =
        BoardMon(Side(species, Nature.ADAMANT, Stats(0, 32, 0, 0, 0, 2), item = null, moveId = null, ability = ability), moves, move = move, source = "Typical build")

    private val chomp = mon("garchomp", "roughskin", listOf("earthquake", "rockslide", "dragonclaw", "protect"), move = "rockslide")
    private val roar = mon("incineroar", "intimidate", listOf("fakeout", "flareblitz", "knockoff", "protect"))
    private val ttar = mon("tyranitar", "sandstream", listOf("rockslide", "knockoff"))

    private val board = SavedBoardState(
        mons = mapOf(
            Spot.YOU_1 to chomp.copy(speStage = -1, side = chomp.side.copy(hpPercent = 40, boost = 1, status = Status.BURN, item = "lifeorb")),
            Spot.FOE_1 to roar,
            Spot.FOE_2 to ttar,
        ),
        field = BoardField(weather = Weather.SAND, terrain = Terrain.GRASSY, trickRoom = true, foeReflect = true, autoIntimidate = false),
        touched = setOf(true),
    )

    @Test fun aBoardComesBackAsItWasSaved() {
        assertEquals(board, decodeBoard(encodeBoard(board), data))
    }

    @Test fun aSpeciesTheDataNoLongerHasDropsOnlyItsSpot() {
        val text = encodeBoard(board).replace("\"tyranitar\"", "\"notamon\"")
        val back = decodeBoard(text, data)!!
        assertEquals(setOf(Spot.YOU_1, Spot.FOE_1), back.mons.keys)
        assertEquals(board.field, back.field)
    }

    @Test fun goneMovesItemsAndUnknownSpotsAreDropped() {
        val text = encodeBoard(board).replace("\"rockslide\"", "\"notamove\"").replace("\"lifeorb\"", "\"notanitem\"").replace("\"FOE_1\"", "\"FOE_9\"")
        val back = decodeBoard(text, data)!!
        assertFalse(Spot.FOE_1 in back.mons)
        val you = back.mons.getValue(Spot.YOU_1)
        assertEquals(listOf("earthquake", "dragonclaw", "protect"), you.moves)
        assertNull(you.move) // the picked move was the gone one
        assertNull(you.side.item)
        assertEquals(listOf("knockoff"), back.mons.getValue(Spot.FOE_2).moves)
    }

    @Test fun unreadableTextIsNoBoard() {
        assertNull(decodeBoard(null, data))
        assertNull(decodeBoard("", data))
        assertNull(decodeBoard("not json", data))
        assertNull(decodeBoard("[1,2]", data))
        // A readable board with a broken mon keeps the rest and the field.
        val back = decodeBoard("""{"mons":[{"spot":"YOU_1","mon":{"side":42}}],"field":{"trickRoom":true}}""", data)!!
        assertTrue(back.mons.isEmpty())
        assertTrue(back.field.trickRoom)
        assertTrue(back.field.autoIntimidate) // a key it doesn't have keeps its default
    }

    @Test fun outOfRangeNumbersAreClamped() {
        val text = encodeBoard(board).replace("\"hpPercent\":40", "\"hpPercent\":400").replace("\"speStage\":-1", "\"speStage\":-9")
        val you = decodeBoard(text, data)!!.mons.getValue(Spot.YOU_1)
        assertEquals(100, you.side.hpPercent)
        assertEquals(-6, you.speStage)
    }

    // --- View model ---

    private fun slot(id: String, moves: List<String>) = TeamSlot(speciesId = id, nature = Nature.ADAMANT, moves = moves + List(4 - moves.size) { null })
    private val teams = listOf(Team(id = "b", name = "Two", slots = listOf(slot("incineroar", listOf("fakeout")), slot("rillaboom", listOf("fakeout")))))

    @Test fun aRestoredBoardIsNotRefilled() {
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(board))
        assertTrue(vm.restored)
        vm.fill(data, teams, null, "")
        // Your side came back with one Pokémon and was touched: the team doesn't replace it.
        assertEquals(board.mons, vm.mons)
        assertEquals(board.field, vm.field)
        assertEquals(board, decodeBoard(vm.saved(), data))
    }

    @Test fun anEmptyUntouchedSideStillFillsAfterARestore() {
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(SavedBoardState(mapOf(Spot.FOE_1 to roar), BoardField(), emptySet())))
        vm.fill(data, teams, null, "")
        assertEquals("incineroar", vm.mons[Spot.YOU_1]?.side?.speciesId)
        assertEquals("rillaboom", vm.mons[Spot.YOU_2]?.side?.speciesId)
    }

    @Test fun nothingSavedStartsAsBefore() {
        val vm = BoardViewModel()
        vm.restore(data, null)
        vm.fill(data, teams, null, "")
        assertEquals(setOf(Spot.YOU_1, Spot.YOU_2), vm.mons.keys)
    }

    @Test fun restoreRunsOnce() {
        val vm = BoardViewModel()
        vm.restore(data, null)
        vm.put(data, Spot.FOE_1, roar)
        vm.restore(data, encodeBoard(board))
        assertEquals(setOf(Spot.FOE_1), vm.mons.keys)
    }

    @Test fun clearGoesBackToTheStartingBoard() {
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(board))
        vm.clear(data, teams, null, "")
        assertEquals(startingBoard(data, teams, null, ""), vm.mons)
        // The plain field, then Rillaboom's Grassy Surge as it comes in; the Intimidate switch is back on.
        assertEquals(BoardField(terrain = Terrain.GRASSY), vm.field)
        assertEquals(SavedBoardState(vm.mons, vm.field, emptySet()), decodeBoard(vm.saved(), data))
    }

    // --- Writer ---

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun theWriterWritesTheNewestBoardAndKeepsItPending() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val written = ArrayList<String>()
        val saver = BoardSaver(scope) { written += it }
        saver.save("a")
        saver.save("b")
        assertEquals("b", saver.pending)
        scope.advanceUntilIdle()
        assertEquals(listOf("b"), written)
        saver.save("c")
        scope.advanceUntilIdle()
        assertEquals(listOf("b", "c"), written)
        assertEquals("c", saver.pending)
        scope.cancel()
    }
}
