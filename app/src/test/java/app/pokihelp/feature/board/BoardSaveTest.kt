package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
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
import org.junit.Assert.assertNotEquals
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
        touched = setOf(Spot.YOU_1, Spot.FOE_2),
    )

    @Test fun aBoardComesBackAsItWasSaved() {
        assertEquals(board, decodeBoard(encodeBoard(board), data))
    }

    @Test fun aSpeciesTheDataNoLongerHasDropsOnlyItsSpot() {
        val text = encodeBoard(board).replace("\"tyranitar\"", "\"notamon\"")
        val back = decodeBoard(text, data)!!
        assertEquals(setOf(Spot.YOU_1, Spot.FOE_1), back.mons.keys)
        assertEquals(board.field, back.field)
        // The dropped spot counts as untouched again, so the board refills it.
        assertEquals(setOf(Spot.YOU_1), back.touched)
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

    @Test fun aSaveFromBeforeTheFiveStagesReadsItsAttackStageForBothAttacks() {
        val old = encodeBoard(board).replace("\"version\":3", "\"version\":2").replace(Regex(",\"(def|spa|spd)Stage\":0"), "")
        assertTrue("version\":2" in old && "spaStage" !in old)
        val you = decodeBoard(old, data)!!.mons.getValue(Spot.YOU_1)
        assertEquals(listOf(1, 0, 1, 0, -1), listOf(Stat.ATK, Stat.DEF, Stat.SPA, Stat.SPD, Stat.SPE).map(you::stage))
        // And once saved again it stays as it is.
        val now = decodeBoard(old, data)!!
        assertEquals(now, decodeBoard(encodeBoard(now), data))
    }

    @Test fun everyNewFieldSwitchAndStageIsKept() {
        val field = BoardField(myAuroraVeil = true, foeHelpingHand = true, myFriendGuard = true, fieldAbilities = setOf("fairyaura"), crit = true)
        val b = SavedBoardState(mapOf(Spot.YOU_1 to chomp.copy(defStage = 2, spaStage = -1, spdStage = 3)), field, setOf(Spot.YOU_1))
        assertEquals(b, decodeBoard(encodeBoard(b), data))
        // An ability that is not a field-wide one is not taken from a file.
        val odd = encodeBoard(b).replace("\"fairyaura\"", "\"hugepower\"")
        assertTrue(decodeBoard(odd, data)!!.field.fieldAbilities.isEmpty())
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

    @Test fun aRestoredBoardWithNothingNewToFillComesBackAsSaved() {
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(board))
        assertTrue(vm.restored)
        vm.fill(data, emptyList(), null, "")
        assertEquals(board.mons, vm.mons)
        assertEquals(board.field, vm.field)
        assertEquals(board, decodeBoard(vm.saved(), data))
    }

    // The most used now: Garchomp, then Tyranitar, then Rillaboom (no sets: typical builds).
    private val usage = MetaFixtures.format(MetaFixtures.mon("garchomp", 1, 0.3), MetaFixtures.mon("tyranitar", 2, 0.2), MetaFixtures.mon("amoonguss", 3, 0.1))

    @Test fun untouchedSlotsRefreshAndTouchedOnesStay() {
        // Saved: you chose Garchomp on YOU_1 and Tyranitar on FOE_2; FOE_1 is last time's top pick; YOU_2 was never filled.
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(SavedBoardState(mapOf(Spot.YOU_1 to chomp, Spot.FOE_1 to roar, Spot.FOE_2 to ttar), BoardField(), setOf(Spot.YOU_1, Spot.FOE_2))))
        vm.fill(data, teams, usage, "Live")
        assertEquals(chomp, vm.mons[Spot.YOU_1])
        assertEquals("rillaboom", vm.mons[Spot.YOU_2]?.side?.speciesId) // your team's second, in its own slot
        assertEquals("garchomp", vm.mons[Spot.FOE_1]?.side?.speciesId) // today's most used replaces last time's
        assertEquals(ttar, vm.mons[Spot.FOE_2])
        // Only a Pokémon that changed comes in: Rillaboom's Grassy Surge; the kept Tyranitar sets no sand again.
        assertEquals(BoardField(terrain = Terrain.GRASSY), vm.field)
        assertEquals(setOf(Spot.YOU_1, Spot.FOE_2), decodeBoard(vm.saved(), data)!!.touched)
    }

    @Test fun anUntouchedFoeSkipsTheOneYouAlreadyChose() {
        val vm = BoardViewModel()
        val garchomp = boardMonFor(data, "garchomp", null, "")!!
        vm.restore(data, encodeBoard(SavedBoardState(mapOf(Spot.FOE_1 to roar, Spot.FOE_2 to garchomp), BoardField(), setOf(Spot.FOE_2))))
        vm.fill(data, emptyList(), usage, "Live")
        assertEquals("tyranitar", vm.mons[Spot.FOE_1]?.side?.speciesId) // Garchomp is already across: the next most used
        assertEquals(garchomp, vm.mons[Spot.FOE_2])
    }

    @Test fun anUntouchedSlotWhoseSpeciesStaysKeepsTheField() {
        // Sand was turned off by hand; Tyranitar is still the most used: it is refreshed but does not set sand again.
        val vm = BoardViewModel()
        val top = MetaFixtures.format(MetaFixtures.mon("tyranitar", 1, 0.3), MetaFixtures.mon("garchomp", 2, 0.2))
        vm.restore(data, encodeBoard(SavedBoardState(mapOf(Spot.FOE_1 to ttar), BoardField(), emptySet())))
        vm.fill(data, emptyList(), top, "Live")
        assertEquals("tyranitar", vm.mons[Spot.FOE_1]?.side?.speciesId)
        assertEquals("garchomp", vm.mons[Spot.FOE_2]?.side?.speciesId)
        assertEquals(Weather.NONE, vm.field.weather)
    }

    @Test fun aSaveFromBeforeSlotFlagsCountsFoesUntouchedAndYourSideTouched() {
        // Before 0.32 one flag per side was saved; here it says the foes were changed, which no longer keeps them.
        val old = Regex(""",\"touchedSpots\":\[[^\]]*\]""").replace(encodeBoard(board), "").replace("\"touched\":[false,true]", "\"touched\":[false]")
        assertFalse("touchedSpots" in old)
        // Your side's saved Pokémon count as chosen; the foes count as the old starting pair, so they refresh.
        assertEquals(setOf(Spot.YOU_1), decodeBoard(old, data)!!.touched)
        val vm = BoardViewModel()
        vm.restore(data, old)
        vm.fill(data, teams, usage, "Live")
        assertEquals(board.mons[Spot.YOU_1], vm.mons[Spot.YOU_1])
        assertEquals("rillaboom", vm.mons[Spot.YOU_2]?.side?.speciesId) // empty and never chosen: filled from your team
        assertEquals(listOf("garchomp", "tyranitar"), listOf(Spot.FOE_1, Spot.FOE_2).map { vm.mons[it]?.side?.speciesId })
        // An old save whose side flag says you changed your side keeps both of your spots, empty or not.
        val sideTouched = old.replace("\"touched\":[false]", "\"touched\":[true]")
        assertTrue("\"touched\":[true]" in sideTouched)
        assertEquals(setOf(Spot.YOU_1, Spot.YOU_2), decodeBoard(sideTouched, data)!!.touched)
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

    @Test fun undoAfterClearBringsBackTheBoardExactly() {
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(board))
        val text = vm.saved()
        val before = vm.clear(data, teams, null, "")
        assertNotEquals(text, vm.saved())
        vm.undoClear(data, before)
        assertEquals(board.mons, vm.mons)
        assertEquals(board.field, vm.field)
        assertEquals(text, vm.saved()) // the same board is saved again, touched slots included
        assertEquals(board, decodeBoard(vm.saved(), data))
    }

    @Test fun undoAfterClearKeepsWhatWasSetSince() {
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(board))
        val cleared = vm.clear(data, emptyList(), null, "")
        vm.put(data, Spot.YOU_1, roar)
        vm.changeField(vm.field.copy(trickRoom = false, myTailwind = true))
        vm.undoClear(data, cleared)
        assertEquals(roar, vm.mons[Spot.YOU_1]) // chosen since: stays
        assertEquals(board.mons[Spot.FOE_2], vm.mons[Spot.FOE_2]) // the rest is back
        assertEquals(BoardField(myTailwind = true), vm.field) // the field was set since: stays
    }

    @Test fun aDataUpdateKeepsTheBoardAndFreesOnlyAGoneSpecies() {
        val vm = BoardViewModel()
        vm.restore(data, encodeBoard(board))
        val less = data.copy(species = data.species.filter { it.id != "tyranitar" }, items = data.items.filter { it.id != "lifeorb" })
        vm.onData(less)
        assertEquals(setOf(Spot.YOU_1, Spot.FOE_1), vm.mons.keys)
        assertNull(vm.mons.getValue(Spot.YOU_1).side.item)
        assertEquals(40, vm.mons.getValue(Spot.YOU_1).side.hpPercent)
        assertEquals(board.field, vm.field)
        assertEquals(setOf(Spot.YOU_1), decodeBoard(vm.saved(), less)!!.touched)
    }

    @Test fun aTeamsLeadTakesYourSideAndSetsItsField() {
        val vm = BoardViewModel()
        vm.restore(data, null)
        vm.put(data, Spot.FOE_1, roar)
        vm.useTeam(data, listOf(ttar, chomp))
        assertEquals(listOf(ttar, chomp), listOf(Spot.YOU_1, Spot.YOU_2).map { vm.mons[it] })
        assertEquals(roar, vm.mons[Spot.FOE_1])
        assertEquals(Weather.SAND, vm.field.weather)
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
