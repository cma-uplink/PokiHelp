package app.pokihelp.feature.teams.brainui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.TestApp
import app.pokihelp.core.designsystem.PokiHelpTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w320dp-h640dp-mdpi", application = TestApp::class)
class MostUsedPicksTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private val picks = listOf("garchomp", "incineroar", "milotic", "whimsicott", "kingambit", "sneasler", "sylveon").map(data.speciesById::getValue)

    @Test fun oneTapPicksAndEveryPictureIsAFullTarget() {
        val got = mutableListOf<String>()
        compose.setContent { PokiHelpTheme { MostUsedPicks(picks) { got += it.id } } }
        picks.take(QUICK_PICKS).forEach { compose.onNodeWithContentDescription(it.name).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick() }
        assertEquals(picks.take(QUICK_PICKS).map { it.id }, got)
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Sylveon") and hasClickAction()).assertDoesNotExist()
    }
}
