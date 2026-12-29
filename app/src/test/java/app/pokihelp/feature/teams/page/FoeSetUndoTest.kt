package app.pokihelp.feature.teams.page

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.installFakeSprites
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Undo changes" on the foe's set page: the set it came with comes back, also when an answer with the edit is still on its way. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class)
class FoeSetUndoTest {
    @Before fun sprites() = installFakeSprites()
    @get:Rule val compose = createComposeRule()
    private val plain = FoeSetsFixture.foes.let { foeThreats(FoeSetsFixture.data, it) }.first { it.key == "garchomp" }.let { it.copy(slot = it.slot.copy(item = "lifeorb"), edited = false) }
    private fun edited(item: String) = plain.copy(slot = plain.slot.copy(item = item), edited = true)
    private var foe by mutableStateOf(plain)
    private val sent = mutableListOf<TeamSlot?>()

    private fun open(first: Foe) {
        foe = first
        compose.setContent { PokiHelpTheme { Surface { FoeSetPage(foe, FoeSetsFixture.data, previewEditorState, { null }, { _, s -> sent += s }) {} } } }
    }
    private fun arrives(next: Foe) { compose.runOnIdle { foe = next }; compose.waitForIdle() }
    private fun undo() { compose.onNodeWithText("Undo changes", useUnmergedTree = true).performScrollTo().performClick(); compose.waitForIdle() }
    private fun shows(item: String) = compose.onNodeWithText(item, useUnmergedTree = true).assertExists()
    private fun noUndo() = assertEquals(0, compose.onAllNodesWithText("Undo changes", useUnmergedTree = true).fetchSemanticsNodes().size)

    @Test fun theOldSetStandsAtOnceAndALateAnswerDoesNotReplaceIt() {
        open(plain)
        noUndo()
        arrives(edited("leftovers"))
        shows("Leftovers")
        undo()
        shows("Life Orb")
        noUndo()
        arrives(edited("choicescarf")) // worked out before the Undo
        shows("Life Orb")
        arrives(plain)
        shows("Life Orb")
        assertEquals(listOf<TeamSlot?>(null), sent)
    }

    /** Opened on a set that was edited before: the page learns the first set only from the answer without the edit. */
    @Test fun aSetEditedEarlierWaitsForItsOwnAnswer() {
        open(edited("leftovers"))
        undo()
        arrives(edited("choicescarf"))
        assertEquals(0, compose.onAllNodesWithText("Choice Scarf", useUnmergedTree = true).fetchSemanticsNodes().size)
        arrives(plain)
        shows("Life Orb")
        noUndo()
    }
}
