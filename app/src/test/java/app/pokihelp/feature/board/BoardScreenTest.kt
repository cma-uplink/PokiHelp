package app.pokihelp.feature.board

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.gridFor
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.pro.ProTool
import app.pokihelp.feature.pro.meaning
import app.pokihelp.feature.pro.proHubSections
import app.pokihelp.feature.search.matchTools
import app.pokihelp.feature.search.searchTools
import app.pokihelp.ui.Routes
import app.pokihelp.ui.titleIconFor
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 14: the Board's words, its starting board and its screen rules (source scan, like RulesLayoutTest). */
class BoardScreenTest {
    private val data = RealData.data

    private fun mon(species: String, ability: String, spe: Int = 0, move: String? = null) =
        BoardMon(Side(species, Nature.ADAMANT, Stats(0, 32, 0, 0, 0, spe), item = null, moveId = null, ability = ability), listOf("fakeout", "flareblitz"), move = move)

    // --- Words ---

    @Test fun stateTextShowsOnlyWhatChanged() {
        val m = mon("incineroar", "blaze")
        assertNull(monStateText(m))
        val hurt = m.copy(speStage = -1, side = m.side.copy(hpPercent = 50, boost = 1, status = Status.BURN))
        assertEquals("HP 50% · Atk +1 · Spe −1 · Burned", monStateText(hurt))
    }

    @Test fun fieldSummaryNamesEachSide() {
        assertEquals("Nothing set", boardFieldSummary(BoardField()))
        assertEquals(
            "Sun, Grassy Terrain, Trick Room, your Tailwind, foe Reflect",
            boardFieldSummary(BoardField(weather = Weather.SUN, terrain = Terrain.GRASSY, trickRoom = true, myTailwind = true, foeReflect = true)),
        )
        assertEquals("Your Light Screen", boardFieldSummary(BoardField(myLightScreen = true)))
        assertEquals("Intimidate off", boardFieldSummary(BoardField(autoIntimidate = false)))
    }

    @Test fun orderWordsNameTheMovePriorityAndTies() {
        val mons = mapOf(Spot.YOU_1 to mon("incineroar", "blaze", move = "fakeout"), Spot.FOE_1 to mon("incineroar", "blaze"), Spot.FOE_2 to mon("incineroar", "blaze"))
        val order = boardOrder(data, mons, BoardField())
        assertEquals("First: Incineroar, Fake Out +3", boardOrderSummary(data, mons, order))
        assertEquals("Incineroar · Fake Out +3", orderLineText(data, mons, order[0]))
        assertEquals("Ties with Incineroar (foe)", tiesText(data, mons, order[1]))
        assertNull(tiesText(data, mons, order[0]))
        val noMove = mapOf(Spot.FOE_1 to mon("garchomp", "roughskin", spe = 32), Spot.YOU_1 to mon("incineroar", "blaze"))
        assertEquals("First: Garchomp (foe)", boardOrderSummary(data, noMove, boardOrder(data, noMove, BoardField())))
    }

    @Test fun hitWords() {
        val mons = mapOf(Spot.YOU_1 to mon("incineroar", "blaze"), Spot.FOE_1 to mon("garchomp", "roughskin"))
        val h = boardHits(data, mons, BoardField(), Spot.YOU_1, "flareblitz").single()
        assertTrue(hitNumbers(h), Regex("""\d+\.\d–\d+\.\d% · .+""").matches(hitNumbers(h)))
        val ghost = mapOf(Spot.YOU_1 to mon("incineroar", "blaze"), Spot.FOE_1 to mon("gengar", "cursedbody"))
        assertEquals("No effect", hitNumbers(boardHits(data, ghost, BoardField(), Spot.YOU_1, "fakeout").single()))
    }

    @Test fun speedRowsGiveYoursASlotAndFoesNone() {
        val mons = mapOf(Spot.YOU_2 to mon("incineroar", "blaze"), Spot.FOE_1 to mon("garchomp", "roughskin", spe = 32))
        val rows = boardSpeedRows(data, mons, boardOrder(data, mons, BoardField()))
        assertEquals(listOf(null, 1), rows.map { it.line.slot })
        assertEquals(Spot.YOU_2, spotOfSlot(1))
    }

    // --- Starting board ---

    private fun slot(id: String, moves: List<String>) = TeamSlot(speciesId = id, nature = Nature.ADAMANT, moves = moves + List(4 - moves.size) { null })

    @Test fun startsWithYourFirstFullPairAndTheTwoMostUsed() {
        val teams = listOf(
            Team(id = "a", name = "One", slots = listOf(slot("garchomp", listOf("earthquake")))),
            Team(id = "b", name = "Two", slots = listOf(slot("incineroar", listOf("fakeout", "flareblitz")), slot("rillaboom", listOf("fakeout")))),
        )
        val board = startingBoard(data, teams, null, "")
        assertEquals("incineroar", board[Spot.YOU_1]?.side?.speciesId)
        assertEquals("rillaboom", board[Spot.YOU_2]?.side?.speciesId)
        assertEquals(listOf("fakeout", "flareblitz"), board[Spot.YOU_1]?.moves)
        assertEquals("Two, slot 1", board[Spot.YOU_1]?.source)
        assertFalse(Spot.FOE_1 in board) // no usage: no foes
    }

    @Test fun anyPokemonWithoutUsageGetsATypicalBuildWithFourMoves() {
        val m = boardMonFor(data, "garchomp", null, "")!!
        assertEquals(TYPICAL_BUILD, m.source)
        assertEquals(4, m.moves.size)
        assertTrue(m.moves.all { data.movesById.getValue(it).category != "Status" })
    }

    @Test fun aSlotTheUserChoseIsNeverRefilled() {
        val vm = BoardViewModel()
        val teams = listOf(Team(id = "b", name = "Two", slots = listOf(slot("incineroar", listOf("fakeout")), slot("rillaboom", listOf("fakeout")))))
        vm.put(data, Spot.YOU_1, boardMonFor(data, "garchomp", null, ""))
        vm.put(data, Spot.FOE_1, null) // emptied by hand: stays empty
        vm.fill(data, teams, null, "")
        assertEquals("garchomp", vm.mons[Spot.YOU_1]?.side?.speciesId)
        assertEquals("rillaboom", vm.mons[Spot.YOU_2]?.side?.speciesId) // never chosen: your team's second
        vm.fill(data, teams, null, "")
        assertEquals("garchomp", vm.mons[Spot.YOU_1]?.side?.speciesId)
        assertFalse(Spot.FOE_1 in vm.mons)
    }

    @Test fun aSetterSetsTheFieldAndAMoveToggles() {
        val vm = BoardViewModel()
        vm.put(data, Spot.FOE_1, mon("tyranitar", "sandstream"))
        assertEquals(Weather.SAND, vm.field.weather)
        vm.pickMove(Spot.FOE_1, "fakeout")
        assertEquals("fakeout", vm.mons[Spot.FOE_1]?.move)
        vm.pickMove(Spot.FOE_1, "fakeout")
        assertNull(vm.mons[Spot.FOE_1]?.move)
    }

    // --- Screen rules ---

    private fun code(path: String) = File("src/main/java/app/pokihelp/$path").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val screen = code("feature/board/BoardScreen.kt")
    private val shell = code("ui/PokiHelpAppUi.kt")

    @Test fun helpCopyIsVerbatimAndBehindOneQuestionMark() {
        assertEquals("Board", BOARD_HELP.title)
        assertEquals("Set the field and see who moves first and what each move does. No guessing of plays.", BOARD_HELP.lines.first())
        assertEquals(1, Regex("HelpInTopBar\\(").findAll(screen).count())
        for (word in listOf("\"Turn order\"", "\"Ties with ", "\"You\"", "\"Foes\"")) {
            assertTrue("missing $word", word in screen || word in code("feature/board/BoardWords.kt"))
        }
    }

    @Test fun noPredictionsAndLayoutRules() {
        val all = screen + code("feature/board/BoardWords.kt") + code("feature/board/BoardLogic.kt")
        assertFalse(Regex("(?i)win ?%|win rate|chance to win").containsMatchIn(all))
        assertFalse("IntrinsicSize.Min" in screen)
        assertFalse("fillMaxHeight" in screen)
        assertFalse("Wardeko" in screen)
        assertTrue("maxLines = 1" in screen && "TextOverflow.Ellipsis" in screen && "48.dp" in screen)
        assertTrue("SpeedLineChart(" in screen) // the Speed line's look for the order
        // Saved between visits, cleared by a Secondary action; the Intimidate switch; the one-target caption over the rows.
        assertTrue("\"Clear board\"" in screen && "\"Intimidate on entry\"" in screen && "hitsCaption(" in screen && "boardSaver" in screen)
        // Clear board offers Undo through the screen's own message bar, as Battle plan's Clear does.
        assertTrue("\"Board cleared\"" in screen && "actionLabel = \"Undo\"" in screen && "PixelSnackbarHost(" in screen && "vm.undoClear(" in screen)
        // At most one gold action: the screen's buttons are all Secondary.
        assertEquals(Regex("PixelButton\\(").findAll(screen).count(), Regex("PixelButtonStyle.Secondary").findAll(screen).count())
    }

    @Test fun routeTitleIconAndAllTools() {
        assertEquals("board", Routes.BOARD)
        assertTrue("composable(Routes.BOARD)" in shell)
        assertTrue("Routes.BOARD -> \"Board\"" in shell)
        assertEquals(IconMeaning.Board, titleIconFor(Routes.BOARD))
        assertNotNull(gridFor(IconMeaning.Board))
        assertEquals(IconMeaning.Board, ProTool.BOARD.meaning)
        assertTrue(ProTool.BOARD in proHubSections().first { it.title == "Battle" }.tools)
        assertEquals(Routes.BOARD, matchTools("sandbox", searchTools()).first().route)
    }
}
