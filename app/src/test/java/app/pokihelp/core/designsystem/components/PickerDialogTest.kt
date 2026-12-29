package app.pokihelp.core.designsystem.components

import android.app.Application
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The centred picker window (owner 2026-12-26): its header, the three ways to close it, and the keyboard never covering the search. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-mdpi", application = Application::class)
class PickerDialogTest {
    @get:Rule val compose = createComposeRule()

    private var closed = 0

    private fun showDialog() = compose.setContent {
        var open by androidx.compose.runtime.remember { mutableStateOf(true) }
        PokiHelpTheme(darkTheme = false) {
            Surface(Modifier.fillMaxSize()) {
                if (open) PickerDialog("Choose move", { closed++; open = false }) { Body() }
            }
        }
    }

    @Composable
    private fun Body() {
        PixelSearchBar("", {}, "Search moves", Modifier.padding(horizontal = 16.dp).testTag("search"))
        LazyColumn(Modifier.fillMaxWidth()) {
            items((1..60).toList()) { Text("Row $it", Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag("row$it")) }
        }
    }

    @Test fun theCardSitsInItsOwnWindowWithTheTitleReadAsAHeading() {
        showDialog()
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithTag(PICKER_DIALOG_TAG).assertIsDisplayed()
        compose.onNode(isHeading() and hasText("Choose move")).assertIsDisplayed()
        // 0.35.0: it opens on the list, with no keyboard: the search waits for a tap.
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test fun theCrossClosesItOnce() {
        showDialog()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
        compose.onNodeWithTag(PICKER_DIALOG_TAG).assertDoesNotExist()
    }

    @Test fun backClosesIt() {
        showDialog()
        compose.runOnUiThread { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(1, closed)
    }

    @Test fun aTapOnTheDimmedPageClosesItButATapOnTheCardDoesNot() {
        showDialog()
        compose.onNodeWithText("Choose move").performClick() // the header's text has no click of its own
        compose.waitForIdle()
        assertEquals(0, closed)
        compose.onNodeWithTag(PICKER_SCRIM_TAG).performTouchInput { click(Offset(8f, 8f)) } // the corner, outside the card
        compose.waitForIdle()
        assertEquals(1, closed)
    }

    @Test fun aLongListStopsAtItsCapAndScrollsInsideTheCard() {
        showDialog()
        val card = compose.onNodeWithTag(PICKER_DIALOG_TAG).getUnclippedBoundsInRoot()
        val height = card.bottom - card.top
        assertTrue("card $height tall", height.value <= 740f * PICKER_DIALOG_MAX_SHARE + 1.5f)
        assertEquals(360f - 2 * PickerDialogMargin.value, (card.right - card.left).value, 0.5f)
        assertTrue(card.top.value >= 16f && card.bottom.value <= 740f - 16f)
    }

    @Test fun theKeyboardPushesTheCardUpSoTheSearchAndFirstRowsStayInView() {
        val keyboard = 320.dp
        compose.setContent {
            PokiHelpTheme(darkTheme = false) {
                Surface(Modifier.fillMaxSize()) { PickerDialogLayout("Choose move", {}, insets = WindowInsets(bottom = keyboard)) { Body() } }
            }
        }
        val above = 740f - keyboard.value
        val card = compose.onNodeWithTag(PICKER_DIALOG_TAG).getUnclippedBoundsInRoot()
        assertTrue("card ends at ${card.bottom}", card.bottom.value <= above - PickerDialogMargin.value + 0.5f && card.top.value >= 0f)
        val search = compose.onNodeWithTag("search").getUnclippedBoundsInRoot()
        assertTrue("search ends at ${search.bottom}", search.top.value >= card.top.value && search.bottom.value <= above)
        compose.onNodeWithTag("row1").assertIsDisplayed()
        val row = compose.onNodeWithTag("row1").getUnclippedBoundsInRoot()
        assertTrue("first row ends at ${row.bottom}", row.bottom.value <= above)
    }

    @Test fun theCapIsTheShareOfTheWindowOrTheRoomBesideTheKeyboard() {
        assertEquals(695.6f, pickerCardMaxHeight(740.dp, 708.dp).value, 0.01f)
        assertEquals(388f, pickerCardMaxHeight(740.dp, 388.dp).value, 0.01f)
    }

    @Test fun theScrimFadesInTheCardsThreeSteps() {
        assertEquals(listOf(0f, 1f / 3, 2f / 3, 1f, 1f), listOf(0f, 0.2f, 0.5f, 0.9f, 1f).map(::pickerScrimAlpha))
    }
}
