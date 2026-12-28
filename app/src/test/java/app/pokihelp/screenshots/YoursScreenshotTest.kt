package app.pokihelp.screenshots

import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.fewPicksLine
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.DontSuggest
import app.pokihelp.feature.settings.DontSuggestHost
import app.pokihelp.feature.settings.EVERY_TEAM
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.settings.SuggestionsForTeam
import app.pokihelp.feature.teams.brainui.FewPicksLine
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.robolectric.shadows.ShadowDialog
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

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val dont = DontSuggest(BlocksStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), scope)
    private val protect = BlockTarget(BlockKind.MOVE, "protect", "Protect")

    @After fun stop() = scope.cancel()

    /** Which teams a block is for, over the page it was asked from. */
    @Test fun scopeSheet() = snapScreen("dont_suggest_scope") {
        SuggestionsHere("t1") { DontSuggestHost(dont.also { it.ask(listOf(protect)) }, BlocksState(emptyList())) }
    }

    /** The message with Undo stands over a sheet that is still open, and its Undo works there. */
    @Test fun undoOverAnOpenSheet() {
        val store = dont.store
        show {
            ActionSheet("Garchomp", listOf(SheetAction("Edit set", PixelIcons.swap, "Moves, item and Stat Points") {}, SheetAction("Remove", PixelIcons.cross, "Take it off the team") {}, SheetAction(DONT_SUGGEST, PixelIcons.cross, "Leave it out of suggestions") {})) {}
            DontSuggestHost(dont, BlocksState(emptyList()))
        }
        compose.runOnIdle { dont.choose(protect, EVERY_TEAM, null) }
        compose.waitForIdle()
        captureScreenRoboImage("$GOLDENS/dont_suggest_undo-${look.tag}.png")
        assertEquals(1, runBlocking { store.state.first().blocks.size })
        val window = ShadowDialog.getLatestDialog().window!!.attributes
        val through = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        assertEquals("the sheet behind still takes touches", through, window.flags and through)
        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertEquals(0, runBlocking { store.state.first().blocks.size })
    }

    /** Under six Pokémon left: said before a build. */
    @Test fun fewPicksLeft() = snap("dont_suggest_few_picks") {
        Column(Modifier.padding(16.dp)) { FewPicksLine(fewPicksLine(brainWithFourLeft)!!) }
    }

    private val brainWithFourLeft by lazy {
        val b = MetaBrainFixture.brain
        val keep = b.roster.distinctBy { it.num }.take(4).mapTo(HashSet()) { it.num }
        DefaultTeamBrain(b.context.copy(blocks = b.roster.filter { it.num !in keep }.mapTo(HashSet()) { Block(BlockKind.POKEMON, it.id) }), MetaBrainFixture.duels)
    }

    @Composable
    private fun SuggestionsHere(team: String, content: @Composable () -> Unit) = CompositionLocalProvider(LocalDontSuggest provides dont) {
        SuggestionsForTeam(team)
        content()
    }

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
