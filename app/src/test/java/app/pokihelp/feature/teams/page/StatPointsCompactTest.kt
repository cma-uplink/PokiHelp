package app.pokihelp.feature.teams.page

import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.feature.teams.previewTeamData
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The slot editor's compact Stat Points (owner, 2026-12-26): the explanation is behind the count, a tap on a stat opens its slider under
 * its row, and the grid is far shorter than the old block (437 dp at 1×, 448 dp at 1.3× in the 0.39.1 goldens).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = TestApp::class)
class StatPointsCompactTest {
    @get:Rule val compose = createComposeRule()

    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in tests")) }) }.build(),
        )
    }

    private fun show(fontScale: Float = 1f) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale), LocalInspectionMode provides true) {
            PokiHelpTheme(darkTheme = false) {
                Surface(Modifier.fillMaxSize()) { SlotEditorPage(previewEditorState, 0, object : TeamEditorActions {}, previewTeamData, null, TeamPageNav(), {}, {}, {}, sources = NoSlotSources) }
            }
        }
    }

    /** A stat: a button whose description starts with the stat's short name and its base. */
    private fun cell(name: String) = hasContentDescription("$name, base", substring = true)

    private fun field(short: String) = hasContentDescription("$short Stat Points, ", substring = true)

    @Test fun theExplanationIsBehindTheCount() {
        show()
        for (gone in listOf("Nature +10%", "Lv 50", "Champions")) compose.onAllNodesWithText(gone, substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Stat Points spent", substring = true).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Tap a stat to edit it", substring = true).assertCountEquals(1)
    }

    @Test fun tappingAStatOpensItsSliderAndTappingItAgainClosesIt() {
        show()
        compose.onAllNodes(field("HP")).assertCountEquals(0) // nothing open at first
        compose.onNode(cell("Atk")).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodes(field("Atk")).assertCountEquals(1)
        assertEquals("Open", compose.onNode(cell("Atk")).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        // The slider's steps say which stat they change.
        compose.onNodeWithContentDescription("Raise Atk").assertExists()
        compose.onNodeWithContentDescription("Lower Atk").assertExists()
        compose.onNode(cell("Atk")).performClick()
        compose.waitForIdle()
        compose.onAllNodes(field("Atk")).assertCountEquals(0)
    }

    @Test fun gridHeightAtNormalText() = checkHeight(1f, OLD_HEIGHT_1X)

    @Test fun gridHeightAtLargeText() = checkHeight(1.3f, OLD_HEIGHT_13X)

    private fun checkHeight(fontScale: Float, old: Int) {
        show(fontScale)
        val top = compose.onNode(cell("HP")).getUnclippedBoundsInRoot().top
        val h = compose.onNode(cell("Spe")).getUnclippedBoundsInRoot().bottom - top
        assertTrue("the grid is $h, want at most ${old * 0.4f} dp", h <= (old * 0.4f).dp)
    }

    private companion object {
        const val OLD_HEIGHT_1X = 437
        const val OLD_HEIGHT_13X = 448
    }
}
