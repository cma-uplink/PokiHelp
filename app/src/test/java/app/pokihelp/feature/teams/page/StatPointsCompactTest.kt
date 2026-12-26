package app.pokihelp.feature.teams.page

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.previewEditorState
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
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
import java.io.IOException

/**
 * The slot editor's compact Stat Points (owner, 2026-12-26): the bar key and column heads are behind the "?", a tap on a stat
 * opens its editor, and the card is at least 30% shorter than the old block (437 dp at 1×, 448 dp at 1.3× in the 0.39.1 goldens).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = Application::class)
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
                Surface(Modifier.fillMaxSize()) { SlotEditorPage(previewEditorState, 0, object : TeamEditorActions {}, null, null, TeamPageNav(), {}, {}, {}) }
            }
        }
    }

    /** A stat tile: a tab whose description starts with the stat's spoken name ("Attack 182, ..." and not "Special Attack ..."). */
    private fun tile(name: String) = SemanticsMatcher("stat tile $name") {
        it.config.getOrNull(SemanticsProperties.Role) == Role.Tab &&
            it.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()?.startsWith("$name ") == true
    }

    private fun field(short: String) = hasContentDescription("$short SP Stat Points,", substring = true)

    @Test fun theKeyAndColumnHeadsAreBehindTheQuestionMark() {
        show()
        for (gone in listOf("Nature +10%", "Lv 50", "Champions")) compose.onAllNodesWithText(gone, substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Help: Stat Points").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("amber what a +10% nature adds", substring = true).assertCountEquals(1)
    }

    @Test fun tappingAStatSelectsItAndOpensItsEditor() {
        show()
        compose.onNode(tile("HP")).assertExists()
        compose.onAllNodes(field("HP")).assertCountEquals(1)
        compose.onAllNodes(field("Atk")).assertCountEquals(0)
        compose.onNode(tile("Attack")).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodes(field("Atk")).assertCountEquals(1)
        compose.onAllNodes(field("HP")).assertCountEquals(0)
        assertEquals(true, compose.onNode(tile("Attack")).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        assertEquals(false, compose.onNode(tile("HP")).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        // The editor's steps and slider say which stat they change.
        compose.onNodeWithContentDescription("Raise Atk SP").assertExists()
        compose.onNodeWithContentDescription("Lower Atk SP").assertExists()
    }

    @Test fun cardHeightAtNormalText() = checkHeight(1f, OLD_HEIGHT_1X)

    @Test fun cardHeightAtLargeText() = checkHeight(1.3f, OLD_HEIGHT_13X)

    private fun checkHeight(fontScale: Float, old: Int) {
        show(fontScale)
        val h = compose.onNodeWithTag(STAT_POINTS_CARD_TAG).getUnclippedBoundsInRoot().height
        println("Stat Points card at ${fontScale}x: $h (was $old dp)")
        assertTrue("card is $h, want at most ${old * 0.7f} dp", h <= (old * 0.7f).dp)
    }

    private companion object {
        const val OLD_HEIGHT_1X = 437
        const val OLD_HEIGHT_13X = 448
    }
}
