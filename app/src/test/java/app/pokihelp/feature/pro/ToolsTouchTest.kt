package app.pokihelp.feature.pro

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createComposeRule
import app.pokihelp.boards.ToolsFixtures
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.quizSet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.drills.DrillRun
import app.pokihelp.feature.drills.DrillRunContent
import app.pokihelp.feature.drills.DrillScores
import app.pokihelp.feature.drills.QuizRecord
import app.pokihelp.feature.drills.QuizState
import app.pokihelp.feature.drills.TrainContent
import app.pokihelp.feature.regulation.RegulationDetailContent
import app.pokihelp.feature.regulation.RegulationScreen
import app.pokihelp.feature.rules.RULES_ASSET
import app.pokihelp.feature.rules.RulesContent
import app.pokihelp.feature.rules.filled
import app.pokihelp.feature.rules.parseRules
import app.pokihelp.feature.rules.usersByRule
import app.pokihelp.feature.speed.PinConfig
import app.pokihelp.feature.speed.SpeedActions
import app.pokihelp.feature.speed.SpeedContent
import app.pokihelp.feature.speed.SpeedInputs
import app.pokihelp.feature.speed.buildSpeedState
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.feature.teams.weakness.FinderActions
import app.pokihelp.feature.teams.weakness.FinderChoice
import app.pokihelp.feature.teams.weakness.FinderMode
import app.pokihelp.feature.teams.weakness.FinderPick
import app.pokihelp.feature.teams.weakness.FinderSuggestions
import app.pokihelp.feature.teams.weakness.FoundFixes
import app.pokihelp.feature.teams.weakness.MatchFinderContent
import app.pokihelp.feature.teams.weakness.PickBasis
import app.pokihelp.feature.teams.weakness.WeaknessContent
import app.pokihelp.feature.teams.weakness.WeaknessUi
import app.pokihelp.feature.teams.weakness.finderUi
import app.pokihelp.feature.teams.weakness.fixLines
import app.pokihelp.feature.typechart.ChartView
import app.pokihelp.feature.typechart.TypeChartContent
import app.pokihelp.installFakeSprites
import java.io.File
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
 * Every tap area of the tools pages is 48 x 48 dp or more, on a normal and on a narrow phone. A part drawn smaller (a 40dp button or chip)
 * counts only when the 48dp Compose gives it are all its own: no other tap area reaches into them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ToolsTouchTest {
    @get:Rule val compose = createComposeRule()
    private val data = ToolsFixtures.data
    private val best = ToolsFixtures.best
    private val rain = ToolsFixtures.rain

    @Before fun sprites() = installFakeSprites()

    private fun speed(i: SpeedInputs): @Composable () -> Unit {
        val state = buildSpeedState(data, i, teams = listOf(rain, ToolsFixtures.sun), usage = ToolsFixtures.usage.asBestPair())
        return { SpeedContent(state, data, object : SpeedActions {}) }
    }

    private fun chart(view: ChartView, picked: List<String>): @Composable () -> Unit = { TypeChartContent(data.typeChart, view, picked, -1, -1, {}, {}, {}, { _, _ -> }, {}) }

    private fun finder(c: FinderChoice): @Composable () -> Unit {
        val ui = finderUi(data, calcRoster(data).take(80), c, listOf("Ground"), setOf("garchomp"), FinderSuggestions(listOf("sneasler", "sylveon", "kingambit", "garchomp", "rillaboom", "basculegion"), "Smogon", false), emptyMap())
        return { MatchFinderContent(ui, data, FinderActions({}, {}, {}, {}, {}, {})) {} }
    }

    private fun weakness(): @Composable () -> Unit {
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
        val detail = brain.weakness(rain.slots, "Ground")
        // Every row the page can have, whatever the score says.
        val lines = fixLines(data, rain, detail)
        return { WeaknessContent(data, WeaknessUi.Ready(rain, detail, listOf("Ground", "Ice", "Fairy"), true), FoundFixes(lines, lines.all.mapNotNull { it.fix }.associateWith { 1.0 }, true), best, {}, {}, {}, {}) }
    }

    private fun rules(): @Composable () -> Unit {
        val file = parseRules(File("src/main/assets/$RULES_ASSET").readText())
        val rules = file.rules.map { it.filled(data.rules) }
        val users = usersByRule(rules, data, best.format)
        return { RulesContent(data, rules, file.checked, best, users, {}) }
    }

    private fun train(at: Int, picks: Int): @Composable () -> Unit {
        val quiz = quizSet(data, best.format, ToolsFixtures.today.toEpochDay())
        return { DrillRunContent(data, DrillRun(DrillMode.SPEED, true, 0, quiz, quiz.take(picks).map { it.right }, at, quiz = true), 3, null, null, {}, {}, {}, {}, {}, {}) }
    }

    private fun pages(): List<Pair<String, @Composable () -> Unit>> = listOf(
        "All tools" to { ProHubContent(proHubSections(), listOf(rain), {}, data = data) },
        "Stat tiers" to speed(SpeedInputs()),
        "Stat tiers, pinned" to speed(SpeedInputs(pin = PinConfig("garchomp"))),
        "Stat tiers, my team" to speed(SpeedInputs(teamMode = true, pin = PinConfig("milotic"))),
        "Type chart" to chart(ChartView.DEFENDING, listOf("Dragon", "Ground")),
        "Type chart, attacking" to chart(ChartView.ATTACKING, listOf("Ice", "Fire")),
        "Finder" to finder(FinderChoice(FinderMode.RESIST, listOf("Fighting", "Poison"), pick = FinderPick("sneasler", PickBasis.TYPES_ONLY))),
        "Finder, by type" to finder(FinderChoice(FinderMode.RESIST, listOf("Ground", "Fairy"), advanced = true)),
        "Weakness" to weakness(),
        "Regulation" to { RegulationScreen("Reg M-D", data.rules, ToolsFixtures.regs, {}, today = ToolsFixtures.today) },
        "One regulation" to { RegulationDetailContent(ToolsFixtures.regs.regulations.last { it.start != null && it.start!! <= ToolsFixtures.today.toString() }.id, ToolsFixtures.regs, data, best, {}, today = ToolsFixtures.today) },
        "Rules guide" to rules(),
        "Train" to { TrainContent(DrillMode.entries, QuizState(QuizRecord(9, 7, 5)), 10, DrillScores(), false, false, null, listOf(rain), null, {}, {}, {}, {}) },
        "Train, answered" to train(2, 3),
        "Train, over" to train(10, 10),
    )

    private fun name(n: SemanticsNode) = (n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ").ifEmpty { n.config.getOrNull(SemanticsActions.OnClick)?.label ?: "?" }

    private fun check(narrow: Boolean) {
        val pages = pages()
        var at by mutableIntStateOf(0)
        compose.setContent { CompositionLocalProvider(LocalNarrowWindow provides narrow) { PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { key(at) { pages[at].second() } } } } }
        val small = pages.indices.flatMap { i ->
            at = i
            compose.waitForIdle()
            val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            val touch = 48 * compose.density.density - 1f
            // The whole search bar takes the tap for its field (searchBarTakesTheTap).
            nodes.filter { SemanticsActions.SetText !in it.config }.filter { n ->
                if (n.size.width >= touch && n.size.height >= touch) return@filter false
                val own = n.touchBoundsInRoot
                own.width < touch || own.height < touch || nodes.any { o -> o.id != n.id && o.touchBoundsInRoot.deflate(1f).overlaps(own) }
            }.map { "${pages[i].first}: ${name(it)} ${(it.size.width / compose.density.density)} x ${it.size.height / compose.density.density}" }
        }
        assertEquals("", small.distinct().joinToString("\n"))
    }

    @Test @Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class) fun searchBarTakesTheTap() {
        compose.setContent { PokiHelpTheme(darkTheme = false) { PixelSearchBar("", {}, "Search", Modifier.testTag("bar")) } }
        val bar = compose.onNodeWithTag("bar")
        assertTrue(bar.fetchSemanticsNode().size.height >= 48 * compose.density.density)
        bar.performTouchInput { click(Offset(4f, 4f)) }
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test @Config(sdk = [35], qualifiers = "w360dp-h4000dp-xhdpi", application = Application::class) fun everyTapAreaOnAPhone() = check(narrow = false)

    @Test @Config(sdk = [35], qualifiers = "w320dp-h4000dp-xhdpi", application = Application::class) fun everyTapAreaOnANarrowPhone() = check(narrow = true)
}
