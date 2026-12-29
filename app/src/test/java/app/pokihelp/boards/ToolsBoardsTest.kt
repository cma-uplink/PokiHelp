package app.pokihelp.boards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.meta.parseRegulationFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Nature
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
import app.pokihelp.feature.teams.weakness.applyFix
import app.pokihelp.feature.teams.weakness.attackTypesFor
import app.pokihelp.feature.teams.weakness.chipTypes
import app.pokihelp.feature.teams.weakness.finderUi
import app.pokihelp.feature.teams.weakness.fixLines
import app.pokihelp.feature.typechart.ChartView
import app.pokihelp.feature.typechart.TypeChartContent
import java.io.File
import java.time.LocalDate
import org.junit.Test

/** Batch 10: All tools, Stat tiers, Type chart, Find by matchup, the weakness page, Regulation, Rules guide and Train, drawn with the bundled game data. */
class ToolsBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data
    private val usage by lazy { parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()) }
    private val best by lazy { usage.asBest(true) }
    private val ranks by lazy { best.format!!.pokemon.associate { it.id to it.rank } }
    private val regs by lazy { parseRegulationFile(File("src/main/assets/meta/regulations.json").readText()) }
    private val today = LocalDate.of(2026, 12, 28)

    private fun slot(id: String, item: String, ability: String, nature: Nature, sp: Stats, vararg moves: String) =
        TeamSlot(speciesId = id, item = item, ability = ability, nature = nature, sp = sp, moves = moves.toList())
    private val rain = Team("t1", "Rain Balance", listOf(
        slot("garchomp", "lifeorb", "roughskin", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "earthquake", "dragonclaw", "rockslide", "protect"),
        slot("basculegion", "choicescarf", "swiftswim", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "wavecrash", "lastrespects", "aquajet", "flipturn"),
        slot("archaludon", "leftovers", "stamina", Nature.MODEST, Stats(32, 0, 2, 32, 0, 0), "electroshot", "dracometeor", "flashcannon", "protect"),
        slot("rillaboom", "miracleseed", "grassysurge", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "grassyglide", "woodhammer", "fakeout", "uturn"),
        slot("pelipper", "focussash", "drizzle", Nature.MODEST, Stats(32, 0, 2, 32, 0, 0), "hurricane", "weatherball", "tailwind", "protect"),
        slot("incineroar", "sitrusberry", "intimidate", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), "fakeout", "flareblitz", "partingshot", "knockoff"),
    ))
    private val sun = Team("t2", "Sun Offense", listOf(slot("kingambit", "blackglasses", "defiant", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "kowtowcleave", "suckerpunch", "ironhead", "protect")))

    private fun page(title: String, tab: Int = 0, rail: Boolean = false, content: @Composable () -> Unit) = show { DexSubPage(title, rail, tab, content) }
    private fun tap(description: String) { compose.onNode(hasContentDescription(description, substring = true) and hasClickAction()).performClick(); compose.waitForIdle() }
    private fun tapText(text: String) { compose.onAllNodes(hasText(text) and hasClickAction()).onFirst().performClick(); compose.waitForIdle() }

    // X1

    @Test @Board("X1-all-tools") fun allTools() { page("All tools") { ProHubContent(proHubSections(), listOf(rain), {}, data = data) }; save() }
    @Test @Board("X1-all-tools-tablet") fun allToolsTablet() { page("All tools", rail = true) { ProHubContent(proHubSections(), listOf(rain), {}, data = data) }; save() }

    // X2

    private fun tiers(i: SpeedInputs, rail: Boolean = false) = page("Stat tiers", rail = rail) {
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

    // X3

    private fun chart(view: ChartView, picked: List<String>, row: Int = -1, col: Int = -1) =
        page("Type chart") { TypeChartContent(data.typeChart, view, picked, row, col, {}, {}, {}, { _, _ -> }, {}) }
    @Test @Board("X3-type-chart") fun typeChart() { chart(ChartView.DEFENDING, listOf("Dragon", "Ground")); save() }
    @Test @Board("X3a-type-chart-attacking") fun attacking() { chart(ChartView.ATTACKING, listOf("Ice")); save() }
    @Test @Board("X3b-type-chart-full") fun fullChart() { chart(ChartView.FULL, emptyList(), ALL_TYPES.indexOf("Ground"), ALL_TYPES.indexOf("Steel")); save() }
    @Test @Board("X3c-type-chart-empty") fun nothingPicked() { chart(ChartView.DEFENDING, emptyList()); save() }

    // X4

    private val owned = setOf("garchomp", "basculegion", "pelipper", "farigiraf", "charizard")
    private val threats = FinderSuggestions(listOf("sneasler", "sylveon", "kingambit", "garchomp", "rillaboom", "basculegion"), "Smogon · Reg M-D · Nov 2026", false)
    private val still = FinderActions({}, {}, {}, {}, {}, {})
    private fun finder(c: FinderChoice) = page("Find by matchup") { MatchFinderContent(finderUi(data, calcRoster(data), c, emptyList(), owned, threats, ranks), data, still) {} }
    private val byType = FinderChoice(FinderMode.RESIST, listOf("Ground", "Fairy"), advanced = true)
    @Test @Board("X4-find-by-matchup") fun matchup() {
        val sneasler = data.speciesById.getValue("sneasler")
        finder(FinderChoice(FinderMode.RESIST, attackTypesFor(sneasler, emptyList()), pick = FinderPick("sneasler", PickBasis.TYPES_ONLY))); save()
    }
    @Test @Board("X4a-find-by-matchup-types") fun matchupTypes() { finder(byType); save() }
    @Test @Board("X4a2-find-by-matchup-verb") fun matchupVerb() { finder(byType); tap("Show Pokémon that: resist"); compose.mainClock.advanceTimeBy(1000); save() }
    @Test @Board("X4b-find-by-matchup-none") fun matchupNone() { finder(FinderChoice(FinderMode.IMMUNE, listOf("Ice", "Fire"), advanced = true)); save() }

    // X5

    @Test @Board("X5-weakness-page") fun weakness() {
        val format = best.format!!
        val foes = BrainThreats(threatSets(format, data, 12).map { it.slot }, "Smogon top 12", "Smogon", false, usageOrder = format.pokemon.map { it.id })
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList(), foes))
        val detail = brain.weakness(rain.slots, "Ground")
        val ui = WeaknessUi.Ready(rain, detail, chipTypes(detail, "Ground", "Ground"), true, foes)
        val now = brain.score(rain.slots).total
        val changes = fixLines(data, rain, detail).all.mapNotNull { it.fix }.associateWith { f -> applyFix(data, rain, f)?.let { brain.score(it.team.slots).total - now } ?: 0.0 }
        page("Weakness", tab = 3) { WeaknessContent(data, ui, changes, best, {}, {}, {}, {}) }; save()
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
    @Test @Board("X8-train") fun trainStart() {
        page("Train") {
            TrainContent(
                DrillMode.entries, QuizRecord(9, 7, 5), 10, DrillScores(mapOf(DrillMode.SPEED to 9, DrillMode.OHKO to 7, DrillMode.LEAD to 6)), false, false, null, listOf(rain), null, {}, {}, {}, {},
                source = { DataLabel(DrillMode.entries, runSourceOf(best), null, data.regulation) },
            )
        }
        save()
    }
    @Test @Board("X8a-train-question") fun question() { train(quizAt(2, speedQuestion, null)); save() }
    @Test @Board("X8b-train-right") fun right() { train(quizAt(2, speedQuestion, speedQuestion.right)); save() }
    @Test @Board("X8c-train-wrong") fun wrong() { val d = quiz.first { it.mode == DrillMode.OHKO && it.right == 2 }; train(quizAt(3, d, 0)); save() }
    @Test @Board("X8c-train-wrong", 640, extra = "type") fun typeQuestion() { val d = quiz.first { it.attack != null }; train(quizAt(3, d, (d.right + 1) % d.options.size)); save() }
    @Test @Board("X8d-train-end") fun end() {
        train(DrillRun(DrillMode.SPEED, true, 0, quiz, quiz.mapIndexed { i, d -> if (i == 3 || i == 7) (d.right + 1) % 3 else d.right }, quiz.size, quiz = true), 6); save()
    }
    @Test @Board("X8e-train-lead") fun lead() {
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
        val d = drillSet(data, best.format, tours, brain, DrillMode.LEAD, 1, count = 1, mine = rain).single()
        train(DrillRun(DrillMode.LEAD, false, 0, List(10) { d }, listOf(d.right), 1))
        tap("Pelipper"); tap("Basculegion"); compose.mainClock.advanceTimeBy(1000); save()
    }
}
