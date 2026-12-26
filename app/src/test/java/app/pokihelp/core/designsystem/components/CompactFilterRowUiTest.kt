package app.pokihelp.core.designsystem.components

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A filter row never scrolls sideways: what does not fit is behind "+N ▾", which opens a centred pop-up with every option. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
class CompactFilterRowUiTest {
    @get:Rule val compose = createComposeRule()
    private val types = listOf("Normal", "Fire", "Water", "Grass", "Electric", "Ice", "Fighting", "Poison", "Ground", "Flying")
    private val on = mutableStateOf(setOf<String>())
    private val picked get() = on.value

    private fun show(width: Int = 300, single: Boolean = false, start: Set<String> = emptySet(), options: List<String> = types) {
        on.value = start
        compose.setContent {
            PokiHelpTheme(darkTheme = false) {
                Surface {
                    Column(Modifier.width(width.dp)) {
                        CompactFilterRow(
                            "Type",
                            options.map { t ->
                                FilterOption(t, t in on.value, { on.value = if (single) (if (t in on.value) emptySet() else setOf(t)) else if (t in on.value) on.value - t else on.value + t })
                            },
                            single = single, onClear = { on.value = emptySet() },
                        )
                    }
                }
            }
        }
    }
    private val inDialog = hasAnyAncestor(hasTestTag(OPTIONS_DIALOG_TAG))
    private fun more() = compose.onNode(hasContentDescription("more Type options", substring = true))
    private fun rowChip(t: String) = compose.onNode(hasText(t) and !inDialog)
    private fun dialogChip(t: String) = compose.onNode(hasText(t) and inDialog)

    @Test fun aNarrowRowShowsSomeChipsAndAMoreChipForTheRest() {
        show()
        rowChip("Normal").assertExists()
        rowChip("Flying").assertDoesNotExist()
        more().assertExists()
        val shown = types.count { compose.onAllNodes(hasText(it) and !inDialog).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("${types.size - shown} more Type options, opens list")).assertExists()
    }

    @Test fun aRowThatFitsShowsEverythingAndNoMoreChip() {
        show(options = types.take(3))
        types.take(3).forEach { rowChip(it).assertExists() }
        more().assertDoesNotExist()
    }

    @Test fun aPickedHiddenOptionIsPromotedIntoTheLine() {
        show(start = setOf("Flying"))
        rowChip("Flying").assertExists().assertIsSelected()
        rowChip("Normal").assertExists()
    }

    @Test fun theMoreChipOpensEveryOptionAndATapPicksAtOnce() {
        show()
        more().performClick()
        compose.waitForIdle()
        types.forEach { dialogChip(it).assertExists() }
        dialogChip("Ground").assertIsNotSelected().performClick()
        dialogChip("Ground").assertIsSelected()
        assertEquals(setOf("Ground"), picked)
        // The pop-up stays open for more picks; the row now shows Ground.
        dialogChip("Poison").performClick()
        assertEquals(setOf("Ground", "Poison"), picked)
        rowChip("Ground").assertIsSelected()
        // Clear empties the row; Done closes the pop-up.
        compose.onNode(hasContentDescription("Clear Type")).performClick()
        assertEquals(emptySet<String>(), picked)
        compose.onNode(hasText("Done")).performClick()
        compose.waitForIdle()
        dialogChip("Ground").assertDoesNotExist()
    }

    @Test fun aOneChoiceRowPicksOneInThePopUpAndHasNoClear() {
        show(single = true)
        more().performClick()
        compose.waitForIdle()
        dialogChip("Ground").performClick()
        dialogChip("Flying").performClick()
        assertEquals(setOf("Flying"), picked)
        dialogChip("Ground").assertIsNotSelected()
    }
}
