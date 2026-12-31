package app.pokihelp.feature.dex

import app.pokihelp.feature.teams.SlotView
import app.pokihelp.feature.teams.page.MiniStrip
import app.pokihelp.core.data.TeamSlot
import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.LocalSpritePeek
import app.pokihelp.core.designsystem.components.PEEK_ACTION
import app.pokihelp.core.designsystem.components.PokemonListRow
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Wave 3 items 22 and 23: the peek on a long press anywhere on a row, and Compare with one side set and the B pick. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = TestApp::class)
class PeekAndCompareTest {
    @get:Rule val compose = createComposeRule()

    /** As the screenshot tests: pictures load nothing, so no request leaves the test. */
    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in tests")) }) }.build(),
        )
    }

    private fun show(peek: ((String) -> Unit)? = null, content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalInspectionMode provides true, LocalSpritePeek provides peek?.let { open -> { id, _, _ -> open(id) } }) {
            PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { content() } }
        }
    }

    private val longClickLabelIsPeek = SemanticsMatcher("long click labelled Peek") { SemanticsActions.OnLongClick in it.config && it.config[SemanticsActions.OnLongClick].label == PEEK_ACTION }

    @Test fun aLongPressAnywhereOnTheRowOpensThePeekOnce() {
        val peeked = mutableListOf<String>()
        var opened = 0
        show({ peeked += it }) { PokemonListRow(445, "Garchomp", listOf("Dragon", "Ground"), "garchomp", onClick = { opened++ }) }
        val row = compose.onNode(hasClickAction() and longClickLabelIsPeek)
        // Well away from the sprite tile: the name and the value side of the row.
        row.performTouchInput { longClick(Offset(width * 0.7f, height / 2f)) }
        compose.waitForIdle()
        assertEquals(listOf("garchomp"), peeked)
        assertEquals(0, opened) // the release after a peek is no tap
        // On the sprite tile too, still once per press (the row and the tile watch the same press).
        row.performTouchInput { longClick(Offset(20f, height / 2f)) }
        compose.waitForIdle()
        assertEquals(listOf("garchomp", "garchomp"), peeked)
        row.performClick()
        assertEquals(1, opened) // the normal tap still opens the page
    }

    @Test fun aHeldTeamMemberHandsOverItsOwnSet() {
        val held = mutableListOf<TeamSlot?>()
        var taps = 0
        val slots = listOf("garchomp", "incineroar").map { TeamSlot(it, item = "sitrusberry") }
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalSpritePeek provides { _, _, own -> held += own }) {
                PokiHelpTheme(darkTheme = false) { Surface { MiniStrip(slots.map { SlotView(it, RealData.data.speciesById[it.speciesId], null, null, emptyList()) }) { taps++ } } }
            }
        }
        val strip = compose.onNode(hasClickAction())
        strip.performTouchInput { longClick(Offset(width / 2f - 20f, height / 2f)) } // the first of the two, left of the middle
        compose.waitForIdle()
        assertEquals(listOf<TeamSlot?>(slots[0]), held)
        assertEquals(0, taps)
        strip.performClick()
        assertEquals(1, taps)
    }

    @Test fun compareOpensWithSideBEmptyAndTheSearchRightThere() {
        show { CompareScreen(RealData.data, "garchomp", null) }
        compose.onNode(hasContentDescription("Empty side", substring = true)).assertExistsCompat()
        compose.onNode(hasSetTextAction()).performTextInput("dragonite")
        compose.waitForIdle()
        compose.onNode(hasClickAction() and hasText("Dragonite")).performClick()
        compose.waitForIdle()
        // Both sides set: the empty side and the search are gone, and the compare cards show.
        assertTrue(compose.onAllNodes(hasContentDescription("Empty side", substring = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        assertFalse(compose.onAllNodes(hasText("Dragonite")).fetchSemanticsNodes().isEmpty())
        // Swap still works.
        compose.onNode(hasContentDescription("Swap sides")).performClick()
        compose.waitForIdle()
        assertFalse(compose.onAllNodes(hasText("Garchomp")).fetchSemanticsNodes().isEmpty())
    }

    @Test fun swapWithOneSideMovesTheEmptySide() {
        show { CompareScreen(RealData.data, "garchomp", null) }
        compose.onNode(hasContentDescription("Swap sides")).performClick()
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Empty side", substring = true)).assertExistsCompat()
        compose.onNode(hasSetTextAction()).performTextInput("kingambit")
        compose.waitForIdle()
        compose.onNode(hasClickAction() and hasText("Kingambit")).performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
    }

    /** "Change" empties one side and brings the search back; both sides can be empty. */
    @Test fun changeEmptiesASideAndTheSearchComesBack() {
        show { CompareScreen(RealData.data, "garchomp", null) }
        compose.onNode(hasClickAction() and hasContentDescription("Change", substring = true)).performClick()
        compose.waitForIdle()
        assertEquals(2, compose.onAllNodes(hasContentDescription("Empty side", substring = true)).fetchSemanticsNodes().size)
        compose.onNode(hasSetTextAction()).performTextInput("dragonite")
        compose.waitForIdle()
        compose.onNode(hasClickAction() and hasText("Dragonite")).performClick()
        compose.waitForIdle()
        assertEquals(1, compose.onAllNodes(hasContentDescription("Empty side", substring = true)).fetchSemanticsNodes().size)
    }

    /** Wave 3 follow-up: a list row is one TalkBack node that reads the name first, then the number and the types. */
    @Test fun aListRowReadsItsNameFirst() {
        show { PokemonListRow(445, "Garchomp", listOf("Dragon", "Ground"), "garchomp", onClick = {}) }
        val node = compose.onNode(hasClickAction()).fetchSemanticsNode()
        val texts = node.config[SemanticsProperties.Text].map { it.text }
        // TalkBack joins them: "Garchomp, number 445, Dragon and Ground".
        assertEquals(listOf("Garchomp", "number 445", "Dragon and Ground"), texts.take(3))
        assertFalse(texts.toString(), texts.any { it == "445" }) // the number is spoken once, after the name
        assertEquals("Garchomp, shiny, number 445, Dragon and Ground", rowSpokenLabelForTest("Garchomp", 445, listOf("Dragon", "Ground"), shiny = true))
    }

    @Test fun compareSearchRowsReadTheirNames() {
        show { CompareScreen(RealData.data, "garchomp", null) }
        compose.onNode(hasSetTextAction()).performTextInput("dragonite")
        compose.waitForIdle()
        val row = compose.onNode(hasClickAction() and hasText("Dragonite")).fetchSemanticsNode()
        assertEquals(listOf("Dragonite", "number 149", "Dragon and Flying"), row.config[SemanticsProperties.Text].map { it.text }.take(3))
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsCompat() { assertExists() }

    private fun rowSpokenLabelForTest(name: String, number: Int, types: List<String>, shiny: Boolean) =
        app.pokihelp.core.designsystem.components.rowSpokenLabel(name, number, types, shiny)
}
