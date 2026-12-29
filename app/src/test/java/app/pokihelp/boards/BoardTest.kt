package app.pokihelp.boards

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.installFakeSprites
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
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

/**
 * The design board a test draws, by its file name without the ending ("H1-home"). [height] in dp replaces the board's own height.
 * With [extra] it is one more picture of the same screen, for a state or size no board shows: <id>-<extra>-<look>.png, at [width] and
 * text size [font] when they are given.
 */
@Target(AnnotationTarget.FUNCTION)
annotation class Board(val id: String, val height: Int = 0, val extra: String = "", val width: Int = 0, val font: Float = 0f)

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
    private var asked = Board("")

    /** The window gets the board's size before the compose rule starts its activity. */
    private val window = TestRule { base: Statement, d: Description ->
        object : Statement() {
            override fun evaluate() {
                val b = checkNotNull(d.getAnnotation(Board::class.java)) { "${d.methodName} needs @Board" }
                val (_, _, boardWidth, h) = checkNotNull(SIZES[b.id]) { "no board ${b.id}" }
                val w = if (b.width > 0) b.width else boardWidth.toInt()
                board = if (b.extra.isEmpty()) b.id else "${b.id}-${b.extra}"
                asked = b
                val height = if (b.height > 0) b.height else h.toInt()
                RuntimeEnvironment.setQualifiers("w${w}dp-h${height}dp-${if (w > height) "land" else "port"}-xhdpi")
                base.evaluate()
            }
        }
    }

    @get:Rule val rules: RuleChain = RuleChain.outerRule(window).around(compose)

    @Before fun sprites() = installFakeSprites()

    val dark get() = look == "dark"

    /** Draws [content] in the app theme, in this look. */
    fun show(content: @Composable () -> Unit) {
        val scale = if (asked.font > 0f) asked.font else if (asked.id.endsWith("font-1.3")) 1.3f else 1f
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale), LocalNarrowWindow provides (asked.width in 1..359)) {
                PokiHelpTheme(darkTheme = dark) { Surface(Modifier.fillMaxSize()) { content() } }
            }
        }
    }

    /** Scrolls the page until [text] stands at its top, for a board that starts in the middle of a page. Twice, as a page's header may shrink. */
    fun bringUp(text: String) = repeat(2) {
        val page = compose.onAllNodes(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).onFirst()
        val top = compose.onAllNodes(hasText(text, ignoreCase = true)).onFirst().fetchSemanticsNode().positionInRoot.y
        page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, top - page.fetchSemanticsNode().positionInRoot.y) }
        compose.waitForIdle()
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
