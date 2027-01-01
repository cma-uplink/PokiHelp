package app.pokihelp.feature.teams.brainui

import android.app.Application
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.RealData
import app.pokihelp.TestApp
import app.pokihelp.core.designsystem.PokiHelpTheme
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Before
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

    /** Without internet no picture loads, and a tap still picks: the picture must not take it to try again. */
    @OptIn(DelicateCoilApi::class)
    @Before fun noPictures() = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(ApplicationProvider.getApplicationContext<Application>()).coroutineContext(Dispatchers.Unconfined)
            .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline")) }) }.build(),
    )

    @Test fun oneTapPicksAndEveryPictureIsAFullTarget() {
        val got = mutableListOf<String>()
        compose.setContent { PokiHelpTheme { MostUsedPicks(picks) { got += it.id } } }
        compose.waitForIdle()
        picks.take(QUICK_PICKS).forEach { compose.onNodeWithContentDescription(it.name).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick() }
        assertEquals(picks.take(QUICK_PICKS).map { it.id }, got)
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Sylveon") and hasClickAction()).assertDoesNotExist()
    }
}
