package app.pokihelp.feature.teams

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Remove move" and "No item" sit small in the sheet's title row, never as a full-width button under the search bar. */
class PickerClearActionTest {
    private fun src(path: String) = File("src/main/java/app/pokihelp/feature/teams/$path").readText()

    @Test fun clearIsASmallTitleActionInBothPickers() {
        for (path in listOf("page/PickerSheet.kt", "TeamSheets.kt")) {
            val s = src(path)
            assertTrue("$path lost SheetClearAction", "SheetClearAction(label, action)" in s)
            assertFalse("$path still has the full-width clear button", "PixelButton(label, action, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross)" in s)
        }
    }
}
