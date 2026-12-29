package app.pokihelp.boards

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.installFakeSprites
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The design board a test draws, by its file name without the ending ("H1-home"). [height] in dp replaces the board's own height. */
@Target(AnnotationTarget.FUNCTION)
annotation class Board(val id: String, val height: Int = 0)

/**
 * Draws one design 0.51 board per test, in light and dark, in a window of exactly the board's size at 2x (src/test/boards/boards.tsv),
 * with font 1.3 for the boards that end in "font-1.3". The picture goes to build/boards/<id>-<look>.png; tools/boards/boards.py puts
 * it beside the design. Not goldens: these run only with -Pboards.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class)
abstract class BoardTest(private val look: String) {
    protected val compose = createComposeRule()
    private var board = ""

    /** The window gets the board's size before the compose rule starts its activity. */
    private val window = TestRule { base: Statement, d: Description ->
        object : Statement() {
            override fun evaluate() {
                val b = checkNotNull(d.getAnnotation(Board::class.java)) { "${d.methodName} needs @Board" }
                val (_, _, w, h) = checkNotNull(SIZES[b.id]) { "no board ${b.id}" }
                board = b.id
                val height = if (b.height > 0) b.height else h.toInt()
                RuntimeEnvironment.setQualifiers("w${w}dp-h${height}dp-${if (w.toInt() > height) "land" else "port"}-xhdpi")
                base.evaluate()
            }
        }
    }

    @get:Rule val rules: RuleChain = RuleChain.outerRule(window).around(compose)

    @Before fun sprites() = installFakeSprites()

    val dark get() = look == "dark"

    /** Draws [content] in the app theme, in this look. */
    fun show(content: @Composable () -> Unit) {
        val scale = if (board.endsWith("font-1.3")) 1.3f else 1f
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                PokiHelpTheme(darkTheme = dark) { Surface(Modifier.fillMaxSize()) { content() } }
            }
        }
    }

    /** Saves everything on the screen, pop-ups and sheets too. After [show] and any taps. [name]: for a picture beside the board's own. */
    @OptIn(ExperimentalRoborazziApi::class)
    fun save(name: String = board) {
        compose.waitForIdle()
        captureScreenRoboImage("build/boards/$name-$look.png")
    }

    /** [show] and [save]. */
    fun board(content: @Composable () -> Unit) { show(content); save() }

    companion object {
        private val SIZES: Map<String, List<String>> by lazy { File("src/test/boards/boards.tsv").readLines().map { it.split('\t') }.associateBy { it[0] } }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks(): List<Array<Any>> = listOf(arrayOf("light"), arrayOf("dark"))
    }
}
