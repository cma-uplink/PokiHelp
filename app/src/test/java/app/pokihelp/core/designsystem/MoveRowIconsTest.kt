package app.pokihelp.core.designsystem

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.moveNumbersSpoken
import app.pokihelp.core.designsystem.components.moveSpokenParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Owner, 0.39: a move row shows its type big at the start and its category small after the name, everywhere. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = Application::class)
class MoveRowIconsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theRowReadsNameTypeCategoryThenNumbers() {
        compose.setContent { PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { MoveRow("Iron Head", "Steel", "Physical", 80, 100, 15, onClick = {}) } } }
        val row = compose.onNode(hasClickAction()).fetchSemanticsNode()
        val spoken = row.config[SemanticsProperties.Text].map { it.text }
        assertEquals(listOf("Iron Head", "Steel", "Physical", "Power 80, accuracy 100, 15 PP"), spoken)
        assertNull(row.config.getOrNull(SemanticsProperties.ContentDescription)) // the icons are silent: no second reading of the type
    }

    @Test fun spokenParts() {
        assertEquals(listOf("Protect", "Normal", "Status"), moveSpokenParts("Protect", "normal", "Status"))
        assertEquals("Power none, accuracy never misses, 10 PP", moveNumbersSpoken(0, null, 10))
    }

    /** Every move row with both icons uses the shared pair: the type tile first, the category symbol after the name. */
    @Test fun everyMoveRowUsesTheSharedPairInTypeThenCategoryOrder() {
        val root = File("src/main/java/app/pokihelp")
        val rows = listOf("core/designsystem/components/MoveRow.kt", "feature/search/SearchRows.kt").map { File(root, it).readText() }
        rows.forEach { src ->
            val body = src.substringAfter(if ("fun SearchMoveRow" in src) "fun SearchMoveRow" else "fun MoveRow(")
            val type = maxOf(body.substringBefore("MoveCategorySymbol(").indexOf("MoveTypeTile("), body.substringBefore("MoveCategorySymbol(").indexOf("TypeIcon(")); val category = body.indexOf("MoveCategorySymbol(")
            assertTrue(type in 0 until category)
            assertTrue("TypeChip(" !in body.substringBefore("\n}\n").substringBefore("\r\n}\r\n"))
        }
        // The big category tile is left only in the category key.
        val tiles = root.walkTopDown().filter { it.extension == "kt" }.filter { "MoveCategoryTile(" in it.readText() }.map { it.name }.toSet()
        assertEquals(setOf("MoveRow.kt", "DetailMoves.kt"), tiles)
    }
}
