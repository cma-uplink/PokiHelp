package app.pokihelp.core.designsystem

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.MOVE_DOWN_ACTION
import app.pokihelp.core.designsystem.components.MOVE_UP_ACTION
import app.pokihelp.core.designsystem.components.ReorderColumn
import app.pokihelp.core.designsystem.components.reorderSpoken
import app.pokihelp.core.designsystem.components.reorderStep
import app.pokihelp.core.designsystem.pixelClickable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Owner, 0.39: long press and drag a move to reorder; TalkBack's Move up / Move down do the same without a drag. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = Application::class)
class ReorderColumnTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aRowTakesANeighboursPlaceOnceItPassesItsMiddle() {
        val h = listOf(100, 100, 100)
        assertEquals(0, reorderStep(h, 2, 0, 40f).pos) // not yet
        reorderStep(h, 2, 0, 60f).let { assertEquals(1, it.pos); assertEquals(-42f, it.dy); assertEquals(listOf(1), it.crossed) }
        reorderStep(h, 2, 0, 200f).let { assertEquals(2, it.pos); assertEquals(-4f, it.dy); assertEquals(listOf(1, 2), it.crossed) }
        reorderStep(h, 2, 2, -60f).let { assertEquals(1, it.pos); assertEquals(42f, it.dy) }
        assertEquals(2, reorderStep(h, 2, 2, 500f).pos) // the last row goes no further
        assertEquals(0, reorderStep(h, 2, 0, -500f).pos)
        // Taller neighbours take more to pass.
        assertEquals(0, reorderStep(listOf(50, 160), 0, 0, 70f).pos)
        assertEquals(1, reorderStep(listOf(50, 160), 0, 0, 90f).pos)
        assertEquals("Iron Head, place 2 of 4", reorderSpoken("Iron Head", 1, 4))
    }

    private fun show(moves: MutableList<String>, opened: MutableList<String> = mutableListOf()) = compose.setContent {
        var list by remember { mutableStateOf(moves.toList()) }
        PokiHelpTheme(darkTheme = false) {
            Surface(Modifier.fillMaxSize()) {
                ReorderColumn(list, { from, to -> list = list.toMutableList().apply { add(to, removeAt(from)) }; moves.clear(); moves += list }, { it }) { k, rowModifier, _ ->
                    Text(k, Modifier.fillMaxWidth().height(48.dp).then(rowModifier).pixelClickable { opened += k })
                }
            }
        }
    }

    @Test fun talkBackMovesARowUpOrDownWithoutADrag() {
        val moves = mutableListOf("Earthquake", "Dragon Claw", "Protect")
        show(moves)
        val labels = { name: String -> compose.onNode(hasText(name)).fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label } }
        assertEquals(listOf(MOVE_DOWN_ACTION), labels("Earthquake"))
        assertEquals(listOf(MOVE_UP_ACTION, MOVE_DOWN_ACTION), labels("Dragon Claw"))
        assertEquals(listOf(MOVE_UP_ACTION), labels("Protect"))
        assertEquals("place 1 of 3", compose.onNode(hasText("Earthquake")).fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        compose.onNode(hasText("Earthquake")).fetchSemanticsNode().config[SemanticsActions.CustomActions].single().action()
        compose.waitForIdle()
        assertEquals(listOf("Dragon Claw", "Earthquake", "Protect"), moves)
        assertEquals("place 2 of 3", compose.onNode(hasText("Earthquake")).fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        // The move is said where it went.
        assertEquals(1, compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Earthquake, place 2 of 3")).fetchSemanticsNodes().size)
    }

    @Test fun longPressAndDragDropsTheRowOnceAndATapStillOpensIt() {
        val moves = mutableListOf("Earthquake", "Dragon Claw", "Protect")
        val opened = mutableListOf<String>()
        show(moves, opened)
        compose.onNode(hasText("Earthquake")).performTouchInput {
            down(Offset(width / 2f, height / 2f))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            // Down past both other rows (48 dp each at mdpi), a step at a time like a finger.
            repeat(12) { moveBy(Offset(0f, 10f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("Dragon Claw", "Protect", "Earthquake"), moves)
        assertEquals(emptyList<String>(), opened) // the drag's release is no tap
        compose.onNode(hasText("Protect")).performClick()
        assertEquals(listOf("Protect"), opened)
        // A long press that doesn't move puts the row back and opens nothing.
        compose.onNode(hasText("Protect")).performTouchInput { down(center); advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100); up() }
        compose.waitForIdle()
        assertEquals(listOf("Dragon Claw", "Protect", "Earthquake"), moves)
        assertEquals(listOf("Protect"), opened)
    }
}
