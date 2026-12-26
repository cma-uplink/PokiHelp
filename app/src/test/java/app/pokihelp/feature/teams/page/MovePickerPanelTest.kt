package app.pokihelp.feature.teams.page

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.teams.learnableMoves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Wave 4: the move picker's inline Filters panel, the count, the CHOSEN block and its ×, and each row read as one sentence. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h2400dp-mdpi", application = Application::class)
class MovePickerPanelTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private val inc = data.speciesById.getValue("incineroar")
    private val moves = learnableMoves(data, inc)
    private fun m(id: String) = data.movesById.getValue(id)
    private val usage = SlotUsage(listOf("fakeout" to 0.98, "flareblitz" to 0.9, "partingshot" to 0.8).map { m(it.first) to it.second }, emptyList(), emptyList(), emptyList(), emptyList(), true, "x", false)
    private val ctx = MovePickContext(inc, "intimidate", 115, 80, listOf(m("fakeout"), m("flareblitz"), null, null), 0, emptyList(), usage, data.typeChart)
    private val picked = mutableListOf<String?>()

    private fun show() = compose.setContent {
        PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { Column { MovePickerBody(moves, ctx, true, { picked += it }, onDetails = {}) } } }
    }

    private fun state(s: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, s)

    @Test fun theCountSaysHowManyMovesMatch() {
        show()
        compose.onNodeWithText(moveCountText(moves.size)).assertExists()
    }

    @Test fun theChosenMoveIsPinnedAndItsCrossClearsThePlace() {
        show()
        compose.onNodeWithText(CHOSEN.uppercase()).assertExists()
        compose.onNode(hasContentDescription("Fake Out, Normal, Physical", substring = true)).assertExists()
        compose.onNodeWithContentDescription("Clear move 1").performClick()
        assertEquals(listOf<String?>(null), picked)
    }

    @Test fun aMoveInAnotherPlaceSaysSoAndATapPicksTheOthers() {
        show()
        val blitz = compose.onNode(hasContentDescription("Flare Blitz, Fire, Physical", substring = true)).fetchSemanticsNode()
        assertTrue(SemanticsProperties.Disabled in blitz.config)
        assertTrue(blitz.config[SemanticsProperties.ContentDescription].single().contains("In move 2"))
        compose.onNode(hasContentDescription("Parting Shot, Dark, Status", substring = true)).performClick()
        assertEquals(listOf<String?>("partingshot"), picked)
    }

    @Test fun filtersOpenInlineAndCountWhatIsOn() {
        show()
        compose.onNode(hasContentDescription("Filters") and state("Collapsed")).performClick()
        compose.onNode(hasContentDescription("Filters") and state("Expanded")).assertExists()
        compose.onNodeWithText("CATEGORY").assertExists()
        compose.onNode(hasText("Same type (STAB)")).assertExists()
        compose.onAllNodesWithText("Status")[0].performClick()
        compose.onNode(hasContentDescription("Filters, 1 on")).assertExists()
        val status = moves.count { it.category == "Status" }
        compose.onNodeWithText(moveCountText(status)).assertExists()
        compose.onNodeWithText("Clear").performClick()
        compose.onNode(hasContentDescription("Filters") and state("Expanded")).assertExists()
        compose.onNodeWithText(moveCountText(moves.size)).assertExists()
    }
}
