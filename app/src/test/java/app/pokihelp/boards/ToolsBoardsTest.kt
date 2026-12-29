package app.pokihelp.boards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.drillSet
import app.pokihelp.core.domain.drills.quizSet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.drills.DataLabel
import app.pokihelp.feature.drills.DrillRun
import app.pokihelp.feature.drills.DrillRunContent
import app.pokihelp.feature.drills.DrillScores
import app.pokihelp.feature.drills.QuizRecord
import app.pokihelp.feature.drills.QuizState
import app.pokihelp.feature.drills.TrainContent
import app.pokihelp.feature.drills.runSourceOf
import app.pokihelp.feature.pro.ProHubContent
import app.pokihelp.feature.pro.proHubSections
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
import app.pokihelp.feature.speed.SpeedNature
import app.pokihelp.feature.speed.buildSpeedState
import app.pokihelp.feature.teams.weakness.FinderActions
import app.pokihelp.feature.teams.weakness.FinderChoice
import app.pokihelp.feature.teams.weakness.FinderMode
import app.pokihelp.feature.teams.weakness.FinderPick
import app.pokihelp.feature.teams.weakness.FinderSuggestions
import app.pokihelp.feature.teams.weakness.MatchFinderContent
import app.pokihelp.feature.teams.weakness.PickBasis
import app.pokihelp.feature.teams.weakness.WeaknessContent
import app.pokihelp.feature.teams.weakness.WeaknessUi
import app.pokihelp.feature.teams.weakness.FoeFacts
import app.pokihelp.feature.teams.weakness.findFixes
import app.pokihelp.feature.teams.weakness.foeSet
import app.pokihelp.feature.teams.weakness.knockOuts
import app.pokihelp.feature.teams.weakness.mainAttackType
import app.pokihelp.feature.teams.weakness.attackTypesFor
import app.pokihelp.feature.teams.weakness.chipTypes
import app.pokihelp.feature.teams.weakness.finderUi
import app.pokihelp.feature.typechart.ChartView
import app.pokihelp.feature.typechart.TypeChartContent
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.Routes
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Batch 10: All tools, Stat tiers, Type chart, Find by matchup, the weakness page, Regulation, Rules guide and Train, drawn with the bundled game data. */
class ToolsBoardsTest(look: String) : BoardTest(look) {
    private val data = ToolsFixtures.data
    private val usage = ToolsFixtures.usage
    private val best = ToolsFixtures.best
    private val ranks by lazy { best.format!!.pokemon.associate { it.id to it.rank } }
    private val regs = ToolsFixtures.regs
    private val today = ToolsFixtures.today
    private val rain = ToolsFixtures.rain
    private val sun = ToolsFixtures.sun

    private fun page(title: String, tab: Int = 0, rail: Boolean = false, route: String? = null, content: @Composable () -> Unit) = show { DexSubPage(title, rail, route = route, tab = BarTab.entries[tab], content = content) }
    private fun tap(description: String) { compose.onNode(hasContentDescription(description, substring = true) and hasClickAction()).performClick(); compose.waitForIdle() }
    private fun tapText(text: String) { compose.onAllNodes(hasText(text) and hasClickAction()).onFirst().performClick(); compose.waitForIdle() }

    // X1

    @Test @Board("X1-all-tools") fun allTools() { page("All tools") { ProHubContent(proHubSections(), listOf(rain), {}, data = data) }; save() }
    @Test @Board("X1-all-tools-tablet") fun allToolsTablet() { page("All tools", rail = true, route = Routes.PRO) { ProHubContent(proHubSections(), listOf(rain), {}, data = data) }; save() }

    // X2

    private fun tiers(i: SpeedInputs, rail: Boolean = false) = page("Stat tiers", rail = rail, route = Routes.SPEED) {
        SpeedContent(remember { buildSpeedState(data, i, teams = listOf(rain, sun), usage = usage.asBestPair()) }, data, object : SpeedActions {})
    }
    private val pinned = SpeedInputs(pin = PinConfig("garchomp"))
    @Test @Board("X2-stat-tiers") fun statTiers() { tiers(pinned); save() }
    @Test @Board("X2-stat-tiers-font-1.3") fun statTiersLargeText() { tiers(pinned); save() }
    @Test @Board("X2-stat-tiers", 720, extra = "narrow", width = 320) fun statTiersNarrow() { tiers(pinned); save() }
    @Test @Board("X2-stat-tiers-tablet") fun statTiersTablet() { tiers(pinned, rail = true); save() }
    @Test @Board("X2a-stat-tiers-modifiers") fun modifiers() { tiers(pinned.copy(tailwind = true)); tapText("Modifiers"); compose.mainClock.advanceTimeBy(1000); save() }
    @Test @Board("X2b-stat-tiers-adjust") fun adjust() { tiers(pinned); tap("Adjust"); compose.mainClock.advanceTimeBy(1000); save() }
    @Test @Board("X2c-stat-tiers-my-team") fun myTeam() {
        tiers(SpeedInputs(teamMode = true, pin = PinConfig("milotic", 32, SpeedNature.NEUTRAL))); save()
    }
    @Test @Board("X2d-stat-tiers-choose") fun choose() { tiers(pinned); tap("Change"); compose.mainClock.advanceTimeBy(1000); save() }
    @Test @Board("X2e-stat-tiers-not-pinned") fun notPinned() { tiers(SpeedInputs()); save() }

    /** Ten Speed SP and a neutral nature: some rows are a little slower ("+") and some tie ("="). */
    @Test @Board("X2-stat-tiers", extra = "ties") fun statTiersTies() {
        val state = buildSpeedState(data, SpeedInputs(pin = PinConfig("garchomp")), teams = listOf(rain, sun), usage = usage.asBestPair())
        val at = state.entries.indexOfFirst { it.diff == 0 }
        page("Stat tiers", route = Routes.SPEED) { SpeedContent(state, data, object : SpeedActions {}) }
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex((at + 2).coerceAtLeast(0)); save()
    }

    // X3

    private fun chart(view: ChartView, picked: List<String>, row: Int = -1, col: Int = -1) =
        page("Type chart") { TypeChartContent(data.typeChart, view, picked, row, col, {}, {}, {}, { _, _ -> }, {}) }
    @Test @Board("X3-type-chart") fun typeChart() { chart(ChartView.DEFENDING, listOf("Dragon", "Ground")); save() }
    @Test @Board("X3a-type-chart-attacking") fun attacking() { chart(ChartView.ATTACKING, listOf("Ice")); save() }
    @Test @Board("X3-type-chart", extra = "quarter") fun quarter() { chart(ChartView.DEFENDING, listOf("Steel", "Fairy")); save() }
    @Test @Board("X3a-type-chart-attacking", extra = "several") fun attackingSeveral() { chart(ChartView.ATTACKING, listOf("Ice", "Ground", "Fire")); save() }
    @Test @Board("X3a-type-chart-attacking", extra = "list") fun attackingList() { chart(ChartView.ATTACKING, listOf("Ice")); tap("Resisted"); compose.mainClock.advanceTimeBy(1000); save() }
    @Test @Board("X3b-type-chart-full") fun fullChart() { chart(ChartView.FULL, emptyList(), ALL_TYPES.indexOf("Ground"), ALL_TYPES.indexOf("Steel")); save() }
    @Test @Board("X3c-type-chart-empty") fun nothingPicked() { chart(ChartView.DEFENDING, emptyList()); save() }

    // X4

    private val owned = setOf("garchomp", "basculegion", "pelipper", "farigiraf", "charizard")
    private val threats = FinderSuggestions(listOf("sneasler", "sylveon", "kingambit", "garchomp", "rillaboom", "basculegion"), "Smogon · Reg M-D · Nov 2026", false)
    private val still = FinderActions({}, {}, {}, {}, {}, {})
    private fun finder(c: FinderChoice) = page("Find by matchup") { MatchFinderContent(finderUi(data, calcRoster(data), c, emptyList(), owned, threats, ranks, facts(c)), data, still) {} }
    private fun facts(c: FinderChoice): FoeFacts {
        val foe = c.pick?.let { data.speciesById.getValue(it.speciesId) } ?: return FoeFacts()
        return FoeFacts(mainAttackType(data, foe, best), knockOuts(data, foeSet(data, foe, best), best, true))
    }
    private val byType = FinderChoice(FinderMode.RESIST, listOf("Ground", "Fairy"), advanced = true)
    @Test @Board("X4-find-by-matchup") fun matchup() {
        val sneasler = data.speciesById.getValue("sneasler")
        finder(FinderChoice(FinderMode.RESIST, attackTypesFor(sneasler, emptyList()), pick = FinderPick("sneasler", PickBasis.TYPES_ONLY))); save()
    }
    @Test @Board("X4a-find-by-matchup-types") fun matchupTypes() { finder(byType); save() }
    @Test @Board("X4a2-find-by-matchup-verb") fun matchupVerb() { finder(byType); tap("Show Pokémon that: resist"); compose.mainClock.advanceTimeBy(1000); save() }
    @Test @Board("X4b-find-by-matchup-none") fun matchupNone() { finder(FinderChoice(FinderMode.IMMUNE, listOf("Ice", "Fire"), advanced = true)); save() }

    // X5

    private fun weaknessPage(team: Team, type: String) {
        val format = best.format!!
        val foes = BrainThreats(threatSets(format, data, 12).map { it.slot }, "Smogon top 12", "Smogon", false, usageOrder = format.pokemon.map { it.id })
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList(), foes))
        val detail = brain.weakness(team.slots, type)
        val ui = WeaknessUi.Ready(team, detail, chipTypes(detail, type, type), true, foes)
        val found = runBlocking { findFixes(brain, data, team, detail) }
        page("Weakness", tab = 3) { WeaknessContent(data, ui, found, best, {}, {}, {}, {}) }
    }
    @Test @Board("X5-weakness-page") fun weakness() { weaknessPage(rain, "Ground"); save() }
    /** The fixes further down the page: with the last place free there are swaps in, too. */
    @Test @Board("X5-weakness-page", extra = "none") fun weaknessNone() {
        weaknessPage(rain.copy(slots = rain.slots.dropLast(1) + TeamSlot()), "Ground")
        compose.onNode(hasText("All Pokémon that resist", substring = true)).performScrollTo(); save()
    }

    // X6

    private fun regulation() = page("Regulation") { RegulationScreen("Reg M-D", data.rules, regs, {}, today = today) }
    @Test @Board("X6-regulation") fun regulationHub() { regulation(); save() }
    @Test @Board("X6a-regulation-detail") fun regulationDetail() {
        page("Regulation") { RegulationDetailContent(regs.regulations.last { it.start != null && it.start!! <= today.toString() }.id, regs, data, best, {}, today = today) }; save()
    }
    @Test @Board("X6b-regulation-no-end") fun regulationNoEnd() = board { RegulationScreen("Reg M-D", data.rules, regs, {}, today = today) } // the top of the page, without its bar

    // X7

    @Test @Board("X7-rules-guide") fun rules() {
        val file = parseRules(File("src/main/assets/$RULES_ASSET").readText())
        val rules = file.rules.map { it.filled(data.rules) }
        page("Rules guide") { RulesContent(data, rules, file.checked, best, usersByRule(rules, data, best.format), {}) }; save()
    }

    // X8

    private val tours by lazy {
        MetaFixtures.tournamentFile(tournaments = listOf(MetaFixtures.tournament("a", 64, teams = listOf(TourTeam(1, 5, 1, 0, rain.slots), TourTeam(2, 5, 1, 0, rain.slots.reversed())))))
    }
    private fun train(run: DrillRun, streak: Int = 5) = page("Train") { DrillRunContent(data, run, streak, null, null, {}, {}, {}, {}, {}, {}) }
    private val quiz by lazy { quizSet(data, best.format, today.toEpochDay()) }
    /** A daily quiz stopped at question [at] + 1, which is [drill]; [pick] null: not answered yet. */
    private fun quizAt(at: Int, drill: Drill, pick: Int?): DrillRun {
        val drills = quiz.toMutableList().also { it[at] = drill }
        return DrillRun(DrillMode.SPEED, true, 0, drills, List(at) { drills[it].right } + listOfNotNull(pick), at, quiz = true)
    }
    private val speedQuestion by lazy { quiz.first { it.mode == DrillMode.SPEED && it.attack == null && it.context.isEmpty() && it.answer != 2 } }
    private fun start(quiz: QuizState, daily: Boolean = false, played: Map<DrillMode, Int> = emptyMap()) {
        page("Train") {
            TrainContent(
                DrillMode.entries, quiz, 10, DrillScores(mapOf(DrillMode.SPEED to 9, DrillMode.OHKO to 7, DrillMode.LEAD to 6), played), daily, false, null, listOf(rain), null, {}, {}, {}, {},
                source = { DataLabel(DrillMode.entries, runSourceOf(best), null, data.regulation) },
            )
        }
        save()
    }
    @Test @Board("X8-train") fun trainStart() = start(QuizState(QuizRecord(9, 7, 5)))
    @Test @Board("X8-train", extra = "played") fun trainPlayed() = start(QuizState(QuizRecord(10, 8, 6)), daily = true, played = mapOf(DrillMode.SPEED to 9))
    @Test @Board("X8-train", extra = "continue") fun trainContinue() = start(QuizState(QuizRecord(10, 2, 6), quizAt(2, quiz[2], quiz[2].right).copy(day = 10)))
    @Test @Board("X8a-train-question") fun question() { train(quizAt(2, speedQuestion, null)); save() }
    @Test @Board("X8b-train-right") fun right() { train(quizAt(2, speedQuestion, speedQuestion.right)); save() }
    @Test @Board("X8c-train-wrong") fun wrong() { val d = quiz.first { it.mode == DrillMode.OHKO && it.right == 2 }; train(quizAt(3, d, 0)); save() }
    @Test @Board("X8c-train-wrong", 640, extra = "type") fun typeQuestion() { val d = quiz.first { it.attack != null }; train(quizAt(3, d, (d.right + 1) % d.options.size)); save() }
    @Test @Board("X8c-train-wrong", extra = "calc") fun wrongCalc() {
        val d = quiz.first { it.mode == DrillMode.OHKO && it.right == 2 }; train(quizAt(3, d, 0))
        compose.onNode(hasText("Open in Calc")).performScrollTo(); save()
    }
    private val ended by lazy { DrillRun(DrillMode.SPEED, true, 0, quiz, quiz.mapIndexed { i, d -> if (i == 3 || i == 7) (d.right + 1) % 3 else d.right }, quiz.size, quiz = true) }
    @Test @Board("X8d-train-end") fun end() { train(ended, 6); save() }
    @Test @Board("X8d-train-end", extra = "list") fun endList() { train(ended, 6); tap("Questions, "); compose.mainClock.advanceTimeBy(1000); save() }
    @Test @Board("X8e-train-lead", extra = "after") fun leadAfter() {
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
        val d = drillSet(data, best.format, tours, brain, DrillMode.LEAD, 1, count = 1, mine = rain).single()
        train(DrillRun(DrillMode.LEAD, false, 0, List(10) { d }, listOf(d.right, d.right), 1)); save()
    }
    @Test @Board("X8e-train-lead") fun lead() {
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
        val d = drillSet(data, best.format, tours, brain, DrillMode.LEAD, 1, count = 1, mine = rain).single()
        train(DrillRun(DrillMode.LEAD, false, 0, List(10) { d }, listOf(d.right), 1))
        tap("Pelipper"); tap("Basculegion"); compose.mainClock.advanceTimeBy(1000); save()
    }
}
