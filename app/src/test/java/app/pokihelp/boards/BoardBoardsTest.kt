package app.pokihelp.boards

import app.pokihelp.ui.Routes
import app.pokihelp.ui.BarTab
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.board.BoardContent
import app.pokihelp.feature.board.BoardField
import app.pokihelp.feature.board.BoardMon
import app.pokihelp.feature.board.Spot
import app.pokihelp.feature.board.boardMonFromSlot
import app.pokihelp.feature.board.boardNumbers
import org.junit.Test

/** V5 to V5c: the Board, with the rain on and a Sneasler that has just used Close Combat. */
class BoardBoardsTest(look: String) : BoardTest(look) {
    private val f = BattleFixtures
    private fun mon(from: List<TeamSlot>, id: String) = boardMonFromSlot(f.data, from.first { it.speciesId == id }, "Rain, slot 1")!!
    private val mons: Map<Spot, BoardMon> = mapOf(
        Spot.FOE_1 to mon(f.sunSlots, "sneasler").copy(defStage = -1, spdStage = -1),
        Spot.FOE_2 to mon(f.sunSlots, "kingambit"),
        Spot.YOU_1 to mon(f.rain.slots, "pelipper"),
        Spot.YOU_2 to mon(f.rain.slots, "garchomp").let { it.copy(side = it.side.copy(hpPercent = 38)) },
    )
    private val rain = BoardField(weather = Weather.RAIN)

    @Composable private fun Board(mons: Map<Spot, BoardMon>, field: BoardField, rail: Boolean = false, teams: List<Team> = f.teams) = DexSubPage("Board", rail, route = Routes.BOARD, tab = BarTab.Teams) {
        BoardContent(f.data, mons, field, boardNumbers(f.data, mons, field) {}, teams, null, {}, { _, _ -> }, { _, _ -> }, { _, _ -> }, {})
    }

    @Test @Board("V5-board") fun play() = board { Board(mons, rain) }
    @Test @Board("V5-board", extra = "320", width = 320, font = 1.3f) fun narrow() = board { Board(mons, rain) }
    @Test @Board("V5-board-tablet") fun tablet() = board { Board(mons, rain, rail = true) }
    @Test @Board("V5c-board-empty") fun empty() = board { Board(emptyMap(), BoardField()) }

    @Test @Board("V5a-board-pokemon") fun pokemon() {
        show { Board(mons, rain) }
        compose.onNodeWithContentDescription("Garchomp, HP 38%", substring = true).performScrollTo().performClick()
        compose.waitForIdle()
        save()
    }

    @Test @Board("V5b-board-move") fun move() {
        show { Board(mons, rain) }
        val actions = compose.onNodeWithContentDescription("Earthquake", substring = true).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { actions.first { it.label.startsWith("Earthquake") }.action() }
        compose.waitForIdle()
        save()
    }

    @Test @Board("V5-board", extra = "field", height = 1000) fun fieldOpen() {
        show { Board(mons, rain) }
        compose.onNodeWithText("Field").performScrollTo().performClick()
        compose.waitForIdle()
        save()
    }

    @Test @Board("V5-board", extra = "order") fun turnOrder() {
        show { Board(mons, rain) }
        compose.onNodeWithText("Turn order", useUnmergedTree = true).performScrollTo().performClick()
        compose.waitForIdle()
        save()
    }
}
