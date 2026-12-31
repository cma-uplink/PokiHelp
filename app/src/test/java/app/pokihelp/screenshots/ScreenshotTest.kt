package app.pokihelp.screenshots

import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.core.designsystem.PokiHelpTheme
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

/** One look a screen is locked in: light and dark at normal text, and light at 1.3× text (the project's large-text rule). */
enum class Look(val tag: String, val dark: Boolean, val fontScale: Float) {
    LIGHT("light", false, 1f),
    DARK("dark", true, 1f),
    LARGE("font1_3", false, 1.3f),
}

/** Where the goldens live (module-relative: Gradle runs unit tests from the module dir). */
const val GOLDENS = "src/test/screenshots"

/**
 * Base for the screenshot tests: every test runs once per [Look] on a 360 dp wide window, with the app theme around the content.
 * Pictures load nothing (an offline image loader, so sprites draw their failed silhouette the same way every run) and the
 * content runs in inspection mode, as in Android Studio previews: bars and shimmer stand still.
 *
 * The plain Application stands in for the app's own, so no store, worker or network starts. SDK 35: Robolectric needs Java 21
 * for 36, and the build runs on JDK 17.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = TestApp::class)
abstract class ScreenshotTest(val look: Look) {
    @get:Rule val compose = createComposeRule()

    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in screenshot tests")) }) }
                .build(),
        )
    }

    /** Draws [content] in this test's look. */
    fun show(content: @Composable () -> Unit) = show(inspection = true, content)

    /** As [show]; [inspection] false draws pictures as the app does (previews filter them), for made-up sprites. */
    fun show(inspection: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, look.fontScale), LocalInspectionMode provides inspection) {
                PokiHelpTheme(darkTheme = look.dark) { Surface(Modifier.fillMaxSize()) { content() } }
            }
        }
    }

    /** Draws [content] and checks it against (or records) the golden "[name]-<look>.png". */
    fun snap(name: String, content: @Composable () -> Unit) {
        show(content)
        compose.onRoot().captureRoboImage("$GOLDENS/$name-${look.tag}.png")
    }

    /** Checks what is on screen now against (or records) the golden "[name]-<look>.png": for a test that [show]s and waits first. */
    fun snapNow(name: String) = compose.onRoot().captureRoboImage("$GOLDENS/$name-${look.tag}.png")

    /** As [snap], for content that opens its own window (a bottom sheet or dialog): every window on the screen is captured. */
    fun snapScreen(name: String, content: @Composable () -> Unit) {
        show(content)
        compose.waitForIdle()
        captureScreenRoboImage("$GOLDENS/$name-${look.tag}.png")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks(): List<Array<Any>> = Look.entries.map { arrayOf(it) }
    }
}
