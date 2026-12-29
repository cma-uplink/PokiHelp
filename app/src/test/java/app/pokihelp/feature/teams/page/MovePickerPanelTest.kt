package app.pokihelp.feature.teams.page

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.Density
import app.pokihelp.core.designsystem.components.FILTER_ROW_TAG
import app.pokihelp.core.designsystem.components.OPTIONS_DIALOG_TAG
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

    /** What the list holds while the panel is open: the chosen move is not in it. */
    private val listed = moves.filter { it.id != "fakeout" }

    private fun show(open: Boolean = false, fontScale: Float = 1f) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
            PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { Column { MovePickerBody(moves, ctx, true, { picked += it }, onDetails = {}, startOpen = open) } } }
        }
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
        compose.onNodeWithContentDescription("Remove Fake Out").performClick()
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
        compose.onNodeWithText("Category").assertExists()
        compose.onNode(hasText("STAB") and hasContentDescription("Same type (STAB)")).assertExists()
        // All three categories fit on their row when the list has the whole 360 dp.
        compose.onNode(hasText("Status") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Filters, 1 on")).assertExists()
        val status = listed.count { it.category == "Status" }
        compose.onNodeWithText(moveCountText(status)).assertExists()
        compose.onNodeWithContentDescription(CLEAR_FILTERS).performClick()
        compose.onNode(hasContentDescription("Filters") and state("Expanded")).assertExists()
        compose.onNodeWithText(moveCountText(listed.size)).assertExists()
    }

    /** Owner rule (no wasted space): four labelled one-line rows, no "All" chips, no tag drop-down, Clear by the Filters button. */
    @Test fun thePanelIsFourCompactRowsWithoutAllChips() {
        show(open = true)
        MOVE_FILTER_ROWS.forEach { compose.onNode(hasText(it) and isHeading()).assertExists() }
        assertEquals(4, compose.onAllNodesWithTag(FILTER_ROW_TAG).fetchSemanticsNodes().size)
        compose.onAllNodesWithText("All").assertCountEquals(0)
        compose.onAllNodesWithText(ANY_TAG).assertCountEquals(0)
        // The tags are options of their own at the end of the More row, behind its "+N ▾"; no row scrolls sideways.
        compose.onNode(hasContentDescription("more More options", substring = true)).assertExists()
        // Clear only shows while a filter is on, and says what it clears.
        compose.onAllNodesWithContentDescription(CLEAR_FILTERS).assertCountEquals(0)
    }

    @Test fun aTapOnAPickedChipClearsItsRow() {
        show(open = true)
        val physical = compose.onNode(hasText("Physical") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
        physical.performClick()
        physical.assertIsSelected()
        compose.onNode(hasContentDescription("Filters, 1 on")).assertExists()
        compose.onNodeWithText(moveCountText(listed.count { it.category == "Physical" })).assertExists()
        physical.performClick()
        physical.assertIsNotSelected()
        compose.onNodeWithText(moveCountText(listed.size)).assertExists()
    }

    @Test fun aTagChipFiltersAndTheClearByTheButtonEmptiesEverything() {
        show(open = true)
        // Contact is past the end of the More row: "+N ▾" opens every option of the row in a pop-up.
        compose.onNode(hasContentDescription("more More options", substring = true)).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Contact") and hasAnyAncestor(hasTestTag(OPTIONS_DIALOG_TAG))).performClick()
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(moveCountText(listed.count { MoveTag.CONTACT.holds(it) })).assertExists()
        compose.onNode(hasContentDescription(CLEAR_FILTERS) and hasClickAction()).performClick()
        compose.onNodeWithText(moveCountText(listed.size)).assertExists()
        compose.onAllNodesWithContentDescription(CLEAR_FILTERS).assertCountEquals(0)
    }

    /** At 360 dp and 1.3x text every row stays one 48 dp line: nothing wraps, and the whole panel is four rows. */
    @Test fun noRowWrapsAt360dpAndLargeText() {
        show(open = true, fontScale = 1.3f)
        val rows = compose.onAllNodesWithTag(FILTER_ROW_TAG).fetchSemanticsNodes()
        assertEquals(4, rows.size)
        val density = compose.density.density
        rows.forEach { assertEquals(48f, it.size.height / density, 0.5f) }
    }
}
