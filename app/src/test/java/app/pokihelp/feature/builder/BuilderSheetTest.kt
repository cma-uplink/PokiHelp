package app.pokihelp.feature.builder

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import app.pokihelp.installFakeSprites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h1200dp-mdpi", application = Application::class)
class BuilderSheetTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private val request = BuilderRequest(BuilderTask.BETTER, BuilderSamples.team)
    private val started = ArrayList<BuilderRequest>()

    @Before fun sprites() = installFakeSprites()

    private fun show(content: @Composable () -> Unit) = compose.setContent { PokiHelpTheme(darkTheme = false) { content() } }
    private fun sheet(r: BuilderRequest = request, styles: List<BuilderStyle> = listOf(BuilderStyle.ANY, BuilderStyle.TAILWIND)) =
        show { BuilderSheet(r, data, styles, { started += it }, {}, topN = 20, usage = { null }) }
    private fun node(text: String) = compose.onNode(hasText(text) and hasClickAction())
    private fun none(text: String) = assertTrue("$text is shown", compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty())

    @Test fun `five choices each with one line of help`() {
        sheet()
        listOf(
            "Make it better overall" to "Raise the grade", "Beat the meta" to "The top Pokémon, or the ones you pick", "Build around a Pokémon" to "Start from your favourite",
            "Fix a weakness" to "“I keep losing to Trick Room”", "Only tune the sets" to "Same Pokémon; new points, items and moves",
        ).forEach { (title, help) -> compose.onNode(hasText(title) and hasText(help)).assertIsEnabled() }
        compose.onNode(hasText("Make it better overall")).assertIsSelected()
    }

    @Test fun `an empty team is offered a strong team and nothing to fix or tune`() {
        sheet(request.copy(slots = BuilderSamples.empty, task = BuilderTask.TUNE))
        compose.onNode(hasText(STRONG_TEAM)).assertIsSelected()
        compose.onNode(hasText("Fix a weakness") and hasText(NEEDS_POKEMON)).assertIsNotEnabled()
        compose.onNode(hasText("Only tune the sets") and hasText(NEEDS_MOVES)).assertIsNotEnabled()
        node("Start").performClick()
        assertEquals(BuilderTask.BETTER, started.single().task)
    }

    @Test fun `tuning needs moves`() {
        sheet(request.copy(slots = BuilderSamples.team.map { it.copy(moves = List(4) { null }) }))
        compose.onNode(hasText("Only tune the sets") and hasText(NEEDS_MOVES)).assertIsNotEnabled()
        compose.onNode(hasText("Fix a weakness")).assertIsEnabled()
    }

    @Test fun `only the styles that can be built are shown`() {
        sheet()
        node("Tailwind").assertHasClickAction()
        none("Perish Song"); none("Trick Room"); none("Weather")
    }

    @Test fun `limit and style go into the request and tuning never swaps`() {
        sheet()
        node("Sets only").performClick()
        node("Tailwind").performClick()
        node("Start").performClick()
        assertEquals(ChangeLimit.SETS to BuilderStyle.TAILWIND, started.last().run { limit to style })
        node("Anything").performClick()
        compose.onNode(hasText("Only tune the sets")).performClick()
        none("Anything")
        node("Start").performClick()
        assertEquals(ChangeLimit.SETS to BuilderStyle.ANY, started.last().run { limit to style })
    }

    @Test fun `a weakness must be chosen before it starts`() {
        sheet(request.copy(task = BuilderTask.FIX))
        compose.onNode(hasContentDescription("Start", substring = true) or hasText("Start")).assertIsNotEnabled()
        node("A type…").performClick()
        node("Rock").performScrollTo().performClick()
        node("Start").performClick()
        assertEquals(BuilderProblem.Type("Rock"), started.single().problem)
    }

    @Test fun `what must stay is locked from here`() {
        sheet()
        compose.onNodeWithContentDescription("Choose what must stay").performClick()
        compose.onNodeWithContentDescription("Lock the whole set of Mega Pinsir").performClick()
        node("Done").performClick()
        compose.onNodeWithContentDescription("Mega Pinsir, locked: Whole set").assertHasClickAction()
        node("Start").performClick()
        assertTrue(wholeLocked(started.single().slots[0]))
    }

    @Test fun `a conflict is told with the way to the locks`() {
        show { BuilderResultPage(BuilderUi.Settle(request, BuilderSamples.conflict), data, BuilderActions(onStart = { started += it })) }
        compose.onNodeWithText(BuilderSamples.conflict.conflicts.single().text).assertExists()
        none(ALLOW_IT)
        node(CHANGE_LOCKS).performClick()
        compose.onNodeWithContentDescription("Lock the whole set of Garchomp").performClick()
        node("Done").performClick()
        assertTrue(wholeLocked(started.single().slots[3]))
    }

    @Test fun `a style that needs more has exactly two ways out`() {
        val need = BuilderSamples.styleNeed(request)
        val settled = ArrayList<BuilderRequest>()
        show { BuilderResultPage(BuilderUi.Settle(request, need), data, BuilderActions(onSettle = { settled += it })) }
        compose.onNodeWithText(need.style!!.text).assertExists()
        val buttons = compose.onAllNodes(hasClickAction() and SemanticsMatcher("has words") { n -> n.config.any { it.key.name == "Text" || it.key.name == "ContentDescription" } }).fetchSemanticsNodes()
            .map { n -> n.config.firstOrNull { it.key.name == "Text" }?.value.toString() }
        assertTrue("$buttons", buttons.any { ALLOW_IT in it })
        compose.onNode((hasText(KEEP_STYLE) or hasContentDescription("Keep the style the team has")) and hasClickAction()).performClick()
        node(ALLOW_IT).performClick()
        assertEquals(listOf(need.style!!.kept, need.style!!.allowed), settled)
    }
}
