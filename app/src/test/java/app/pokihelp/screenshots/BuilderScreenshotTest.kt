package app.pokihelp.screenshots

import app.pokihelp.feature.teams.page.TuneWays
import app.pokihelp.feature.teams.page.TuneSetSheet
import app.pokihelp.feature.teams.page.BuilderButtons
import app.pokihelp.feature.teams.page.BuilderPage
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderResult
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.feature.builder.BuilderActions
import app.pokihelp.feature.builder.BuilderResultPage
import app.pokihelp.feature.builder.BuilderSamples
import app.pokihelp.feature.builder.BuilderSheet
import app.pokihelp.feature.builder.BuilderUi
import app.pokihelp.feature.builder.ChoiceCards
import app.pokihelp.feature.builder.LockPart
import app.pokihelp.feature.builder.LocksSheet
import app.pokihelp.feature.builder.OwnUi
import app.pokihelp.feature.builder.lockWhole
import app.pokihelp.feature.builder.withLock
import app.pokihelp.installFakeSprites
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The builder's looks: a phone in both themes, the narrowest phone with the largest text, a phone on its side and a tablet. */
enum class BuilderLook(val tag: String, val window: String, val dark: Boolean = false, val font: Float = 1f) {
    LIGHT("light", "w393dp-h852dp-port-mdpi"), DARK("dark", "w393dp-h852dp-port-mdpi", dark = true),
    SMALL("small_font2", "w320dp-h1500dp-port-mdpi", font = 2f), LAND("land", "w800dp-h360dp-land-mdpi"), TABLET("tablet", "w1000dp-h760dp-land-mdpi"),
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = TestApp::class)
class BuilderScreenshotTest(private val look: BuilderLook) {
    private val compose = createComposeRule()

    /** The window gets its size and text before the compose rule starts its activity: sheets and dialogs read both from the window. */
    private val window = TestRule { base: Statement, _: Description ->
        object : Statement() {
            override fun evaluate() {
                RuntimeEnvironment.setQualifiers(look.window)
                RuntimeEnvironment.setFontScale(look.font)
                base.evaluate()
            }
        }
    }

    @get:Rule val rules: RuleChain = RuleChain.outerRule(window).around(compose)
    @Before fun sprites() = installFakeSprites()

    private val data = RealData.data
    private val request = BuilderRequest(BuilderTask.BETTER, BuilderSamples.team)

    private fun snap(name: String, act: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalNarrowWindow provides (look == BuilderLook.SMALL)) { PokiHelpTheme(darkTheme = look.dark) { Surface(Modifier.fillMaxSize()) { content() } } }
        }
        compose.waitForIdle()
        act()
        compose.waitForIdle()
        captureScreenRoboImage("$GOLDENS/builder_$name-${look.tag}.png")
    }

    @Composable private fun PopUp(r: BuilderRequest) = BuilderSheet(r, data, BuilderStyle.entries - BuilderStyle.PERISH_SONG, {}, {}, topN = 20, usage = { null })
    @Composable private fun Page(ui: BuilderUi) = BuilderResultPage(ui, data, BuilderActions(), usage = { null })
    private fun done(r: BuilderResult) = BuilderUi.Done(r.request, r, r.changes.indices.toSet(), r.after)
    private fun click(text: String) = compose.onAllNodesWithText(text)[0].performClick()

    @Test fun popUp() = snap("popup") { PopUp(request) }
    @Test fun popUpMeta() = snap("popup_meta", { click("Beat the meta") }) { PopUp(request.copy(foes = setOf("rillaboom"))) }
    @Test fun popUpFix() = snap("popup_fix", { compose.onAllNodesWithText("More options", substring = true)[0].performClick() }) {
        PopUp(request.copy(task = BuilderTask.FIX, problem = BuilderProblem.Type("Rock"), slots = BuilderSamples.put(0, lockWhole(BuilderSamples.pinsir, true))))
    }
    @Test fun emptyTeam() = snap("popup_empty") { PopUp(request.copy(slots = BuilderSamples.empty)) }
    @Test fun result() = snap("result") { Page(done(BuilderSamples.result)) }
    @Test fun resultScoring() = snap("result_scoring") { Page(done(BuilderSamples.result.copy(timedOut = true)).copy(ticked = setOf(0), score = null, teamChanged = true)) }
    @Test fun nothingBetter() = snap("nothing") { Page(done(BuilderSamples.nothing)) }
    @Test fun choice() = snap("choice") { Choice() }
    @Test fun compared() = snap("choice_compared", { compose.onNodeWithText("Corviknight", useUnmergedTree = true).performClick() }) { Choice() }
    @Test fun ownRisky() = snap("own_risky") { Page(done(BuilderSamples.nothing).copy(own = OwnUi("sylveon", BuilderSamples.risky))) }
    @Test fun locks() = snap("locks") {
        val slots = BuilderSamples.put(0, lockWhole(BuilderSamples.pinsir, true)).toMutableList().also { it[2] = withLock(withLock(it[2], LockPart.ITEM, true), LockPart.MOVE1, true) }
        LocksSheet(slots, data, {}, {}, startOpen = 2)
    }
    @Test fun styleNeed() = snap("style_need") { Page(BuilderUi.Settle(request, BuilderSamples.styleNeed(request))) }
    @Test fun conflict() = snap("conflict") { Page(BuilderUi.Settle(request, BuilderSamples.conflict)) }
    @Test fun allLocked() = snap("all_locked") { Page(BuilderUi.AllLocked(request)) }
    @Test fun working() = snap("working") { Page(BuilderUi.Working(request, BuilderProgress(0.4f, "Trying Swampert"))) }
    @Test fun teams() = snap("teams") { Page(BuilderUi.Teams(request, BuilderSamples.teams)) }

    /** On the team page: the answer with its title and Back, the buttons that open it, and the ways to tune one set. */
    @Test fun page() = snap("page") { BuilderPage(done(BuilderSamples.result), data, BuilderActions(), {}) { null } }
    @Test fun buttons() = snap("buttons") {
        Column(Modifier.padding(horizontal = screenPadding())) { BuilderButtons({}, null); BuilderButtons({}, {}, 1); BuilderButtons({}, {}, 3); BuilderButtons(null, null) }
    }
    @Test fun tune() = snap("tune") { TuneSetSheet(TuneWays({}, {}, {}, {})) {} }

    @Composable private fun Choice() = Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = screenPadding())) {
        ChoiceCards(BuilderSamples.choice, data, {}, { _, _ -> }, {})
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks(): List<Array<Any>> = BuilderLook.entries.map { arrayOf(it) }
    }
}
