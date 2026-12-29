package app.pokihelp.feature.search

import android.app.Application
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.PokiHelpTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A result row is one button, and TalkBack hears its name with what the row shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SearchRowsSpokenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aMoveRowSaysItsNameTypeCategoryPowerAndEffect() {
        val quake = RealData.data.movesById.getValue("earthquake")
        compose.setContent { PokiHelpTheme { SearchMoveRow(quake, {}) } }
        compose.onNode(hasClickAction()).assertHasClickAction().assertContentDescriptionEquals("Earthquake, Ground, Physical, 100 power. ${quake.desc}")
    }
}
