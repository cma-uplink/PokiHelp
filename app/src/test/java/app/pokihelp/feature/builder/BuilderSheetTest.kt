package app.pokihelp.feature.builder

import app.pokihelp.TestApp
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
import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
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
@Config(sdk = [35], qualifiers = "w393dp-h1200dp-mdpi", application = TestApp::class)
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

    private fun open() = node(MORE_OPTIONS).performClick()

    @Test fun `each choice says what it does and starts with one tap`() {
        sheet()
        compose.onNode(hasText("Make the team better") and hasText("Swaps up to 2 Pokémon")).performClick()
        compose.onNode(hasText(KEEP_POKEMON) and hasText("Only better moves, items and points")).performClick()
        assertEquals(listOf(BuilderTask.BETTER to ChangeLimit.FEW, BuilderTask.TUNE to ChangeLimit.SETS), started.map { it.task to it.limit })
        none("Start"); none("Style"); none("Change")
        node(ONLY_OWNED).assertHasClickAction()
    }

    @Test fun `free places are named`() {
        sheet(request.copy(slots = BuilderSamples.team.take(4) + List(2) { TeamSlot() }))
        compose.onNode(hasText("Fills 2 places, swaps up to 2 Pokémon")).assertIsEnabled()
    }

    @Test fun `the meta asks how many and adds the picked ones`() {
        sheet(request.copy(foes = setOf("rillaboom")))
        node(BEAT_META).performClick()
        assertTrue(started.isEmpty())
        compose.onNodeWithContentDescription("Top 20").assertIsSelected()
        compose.onNodeWithContentDescription("Top 50").performClick()
        compose.onNodeWithContentDescription("Rillaboom, take off the list").assertHasClickAction()
        node(FIND_CHANGES).performClick()
        assertEquals(Triple(BuilderTask.META, 50, setOf("rillaboom")), started.single().run { Triple(task, top, foes) })
    }

    @Test fun `an empty team can only be built`() {
        sheet(request.copy(slots = BuilderSamples.empty, task = BuilderTask.TUNE))
        none(KEEP_POKEMON); none(BEAT_META)
        node("Build around a Pokémon").assertHasClickAction()
        node(STRONG_TEAM).performClick()
        assertEquals(BuilderTask.BETTER, started.single().task)
    }

    @Test fun `tuning needs moves`() {
        sheet(request.copy(slots = BuilderSamples.team.map { it.copy(moves = List(4) { null }) }))
        compose.onNode(hasText(KEEP_POKEMON) and hasText(NEEDS_MOVES)).assertIsNotEnabled()
        compose.onNode(hasText(BEAT_META)).assertIsEnabled()
    }

    @Test fun `only the styles that can be built are shown`() {
        sheet()
        open()
        node("Tailwind").assertHasClickAction()
        none("Perish Song"); none("Trick Room"); none("Weather"); none("Sets only")
    }

    @Test fun `the options go into the request and the fold names them`() {
        sheet()
        open()
        node("Anything").performClick()
        node("Tailwind").performClick()
        compose.onNodeWithText("$MORE_OPTIONS: may change anything, Tailwind").assertExists()
        node("Make the team better").performClick()
        assertEquals(ChangeLimit.ANY to BuilderStyle.TAILWIND, started.last().run { limit to style })
        node(KEEP_POKEMON).performClick()
        assertEquals(ChangeLimit.SETS to BuilderStyle.ANY, started.last().run { limit to style })
    }

    @Test fun `a problem it was opened with comes first`() {
        val p = BuilderProblem.Type("Rock")
        sheet(request.copy(task = BuilderTask.FIX, problem = p))
        node("Fix: Rock attacks").performClick()
        assertEquals(p, started.single().problem)
        node("Make the team better").performClick()
        assertEquals(null, started.last().problem)
    }

    @Test fun `what must stay is locked from here`() {
        sheet()
        open()
        compose.onNodeWithContentDescription("Choose what must stay").performClick()
        compose.onNodeWithContentDescription("Lock the whole set of Mega Pinsir").performClick()
        node("Done").performClick()
        compose.onNodeWithContentDescription("Mega Pinsir, locked: Whole set").assertHasClickAction()
        node("Make the team better").performClick()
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
