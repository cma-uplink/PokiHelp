package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.pokihelp.TestApp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.brain.MetaBrainFixture
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The "vs Top 20" button never covers the grade or its two lines, also in a parent that stacks what it holds (as the tour's box does). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApp::class)
class GradeRowTest {
    @get:Rule val compose = createComposeRule()

    private fun draw(scale: Float) {
        val b = MetaBrainFixture.brain
        val score = b.score(MetaBrainFixture.tournaments.tournaments.first().teams.first().slots)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                PokiHelpTheme { Box(Modifier.width(328.dp)) { GradeRow(score, false, {}) { Text("vs Top 20") } } }
            }
        }
    }

    private fun grade() = compose.onNodeWithContentDescription("Strongest", substring = true).fetchSemanticsNode().boundsInRoot
    private fun button() = compose.onNodeWithText("vs Top 20").fetchSemanticsNode().boundsInRoot

    @Test fun largeTextPutsTheButtonUnderTheGrade() { draw(1.3f); assertTrue("${grade()} ${button()}", button().top >= grade().bottom) }

    @Test fun normalTextPutsItBeside() { draw(1f); assertTrue("${grade()} ${button()}", button().left >= grade().right) }
}
