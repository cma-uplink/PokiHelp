package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.OptionsDialogBody
import app.pokihelp.core.designsystem.components.PickerDialogLayout
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.feature.teams.page.LearnRowBody
import app.pokihelp.feature.teams.page.LearnState
import app.pokihelp.RealData
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.feature.dex.PeekBody
import app.pokihelp.feature.dex.peekCard
import app.pokihelp.feature.settings.BlocksBody
import app.pokihelp.feature.settings.ClearBlocksBody
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.settings.LinkSettingRow
import app.pokihelp.feature.settings.SettingsGroup
import app.pokihelp.feature.settings.blockRows
import app.pokihelp.feature.settings.blocksLine
import org.junit.Test

/** 0.50.0, "yours": weights learned from the match log, and the Don't suggest list. */
class YoursScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val foes = listOf("Sneasler" to 1.6, "Kingambit" to 1.4, "Garchomp" to 1.2, "Incineroar" to 1.1)

    /** The Top N dialog with "Learn from my games" under its sizes. */
    @Test fun topFoesDialog() = snap("top_foes_learn") {
        PixelDialogSurface {
            OptionsDialogBody("Top foes", TEAM_FOE_COUNTS.map { n -> FilterOption("Top $n", n == 20, {}, role = Role.RadioButton) }, true, {}, below = { LearnRowBody(LearnState(true, 24, foes)) {} })
        }
    }

    /** The row before it has learned, with one foe, with nothing to say, and off. */
    @Test fun learnRowStates() = snap("learn_row_states") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(LearnState(true, 3), LearnState(true, 12, foes.take(1)), LearnState(true, 12), LearnState(false, 12, foes)).forEach { LearnRowBody(it) {} }
        }
    }

    private val blocks = listOf(
        Block(BlockKind.POKEMON, "garchomp"), Block(BlockKind.POKEMON, "farigiraf", "t1"), Block(BlockKind.MOVE, "partingshot", "t1"), Block(BlockKind.MOVE, "protect"),
        Block(BlockKind.ITEM, "choicescarf", "gone"),
    )

    /** Settings › Suggestions › Don't suggest. */
    @Test fun blocksList() = snap("dont_suggest_list") {
        val s = BlocksState(blocks)
        PickerDialogLayout(DONT_SUGGEST, {}, insets = WindowInsets(0)) { BlocksBody(s, blockRows(RealData.data, blocks, mapOf("t1" to "Rain offense")), {}, {}) }
    }

    @Test fun blocksEmpty() = snap("dont_suggest_empty") { PickerDialogLayout(DONT_SUGGEST, {}, insets = WindowInsets(0)) { BlocksBody(BlocksState(emptyList()), emptyList(), {}, {}) } }

    @Test fun blocksUnreadable() = snap("dont_suggest_unreadable") {
        PickerDialogLayout(DONT_SUGGEST, {}, insets = WindowInsets(0)) { BlocksBody(BlocksState(emptyList(), error = true), emptyList(), {}, {}) }
    }

    @Test fun blocksClearAndSettingsRow() = snap("dont_suggest_states") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelDialogSurface { ClearBlocksBody(5, {}) {} }
            SettingsGroup("Suggestions", IconMeaning.BestSix) { LinkSettingRow(DONT_SUGGEST, blocksLine(BlocksState(blocks)), {}) }
        }
    }

    /** The peek card's four buttons. */
    @Test fun peekWithDontSuggest() = snap("peek_dont_suggest") {
        PeekBody(
            peekCard(RealData.data.speciesById.getValue("garchomp"), RealData.data, null, null, true), {}, onAddToTeam = {}, onCompare = {}, onDontSuggest = {},
        )
    }
}
