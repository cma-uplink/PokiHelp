package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelNavigationBar
import app.pokihelp.core.designsystem.components.PixelNavigationRail
import app.pokihelp.core.designsystem.components.StepButton
import app.pokihelp.core.designsystem.components.WIDE_UNIT_MAX
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.core.domain.pro.prep.SpreadPlan
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.prep.FoeBuild
import app.pokihelp.feature.prep.FoeSpeed
import app.pokihelp.feature.prep.GoalFieldActions
import app.pokihelp.feature.prep.GoalFields
import app.pokihelp.feature.prep.GoalForm
import app.pokihelp.feature.prep.GoalKind
import app.pokihelp.feature.prep.GoalSheet
import app.pokihelp.feature.prep.KO_ODDS_HELP
import app.pokihelp.feature.prep.KoOddsPage
import app.pokihelp.feature.prep.KoOddsState
import app.pokihelp.feature.prep.OPTIMIZER_HELP
import app.pokihelp.feature.prep.OptimizerActions
import app.pokihelp.feature.prep.OptimizerPage
import app.pokihelp.feature.prep.OptimizerUi
import app.pokihelp.feature.prep.PlanList
import app.pokihelp.feature.prep.PrepStart
import app.pokihelp.feature.prep.TestMove
import app.pokihelp.feature.prep.UsePlan
import app.pokihelp.feature.prep.VS_META_HELP
import app.pokihelp.feature.prep.VsMetaActions
import app.pokihelp.feature.prep.VsMetaLinePage
import app.pokihelp.feature.prep.VsMetaPage
import app.pokihelp.feature.prep.VsMetaRows
import app.pokihelp.feature.prep.VsMetaSetup
import app.pokihelp.feature.prep.VsMetaSetupSheet
import app.pokihelp.feature.prep.VsMetaUi
import app.pokihelp.feature.prep.doneRows
import app.pokihelp.feature.prep.goalDraft
import app.pokihelp.feature.prep.oddsAnswer
import app.pokihelp.feature.prep.partnerSide
import app.pokihelp.feature.prep.prepSetFromCalc
import app.pokihelp.feature.prep.setupLine
import app.pokihelp.feature.prep.spreadAnswer
import app.pokihelp.feature.prep.vsMetaRowKey
import app.pokihelp.ui.SubTopBar
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.Test

/** The design boards of the prep tools (C14 to C16), drawn by the screens' own composables with the real engines. */
class PrepBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText()).asBestPair().doubles.format!!

    /** A page over a tab: the shell's top bar with the back arrow, and the bottom bar or the rail where the board has it. */
    private fun push(title: String, help: HelpTopic? = null, bar: Boolean = false, rail: Boolean = false, actions: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) = show {
        Row(Modifier.fillMaxSize()) {
            if (rail) PixelNavigationRail(NAV, 2, {})
            Column(Modifier.weight(1f)) {
                SubTopBar(title, help, { actions?.invoke() }) {}
                Box(Modifier.weight(1f)) { content() }
                if (bar) PixelNavigationBar(NAV, 2, {})
            }
        }
    }

    // ---- C14 Vs the meta ----

    private val moves = listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum")
    private val mine = prepSetFromCalc(data, defaultInputs(data).let { it.copy(attacker = it.attacker.copy(setMoves = moves)) }).let { it.copy(slot = it.slot.copy(moves = moves)) }
    private val setup = VsMetaSetup()
    private val rows by lazy {
        val run = MassCalcs.create()
        val threats = threatSets(usage, data, setup.top)
        val perMove = moves.associateWith { m -> run.run(data, mine.slot.copy(moves = listOf(m, null, null, null)), threats, setup.options(true)) }
        doneRows(data, perMove, null, emptyMap(), moves, moves.toSet())
    }
    private fun ui(rows: VsMetaRows = this.rows) = VsMetaUi(mine, setup, setupLine(setup, 4, 4), rows, rankOnly = false)
    private val none = object : VsMetaActions {}

    @Test @Board("C14-vs-meta") fun vsMeta() { push("Vs the meta", VS_META_HELP, bar = true) { VsMetaPage(data, ui(), none) }; save() }
    @Test @Board("C14-vs-meta-tablet") fun vsMetaTablet() {
        val fourth = vsMetaRowKey((rows as VsMetaRows.Done).rows[3])
        push("Vs the meta", VS_META_HELP, rail = true) { VsMetaPage(data, ui().copy(open = fourth), none) }; save()
    }
    @Test @Board("C14a-vs-meta-test") fun vsMetaTest() {
        push("Vs the meta", VS_META_HELP) {
            VsMetaPage(data, ui(), none)
            VsMetaSetupSheet(setup, moves.map { data.movesById.getValue(it).run { TestMove(id, name, type, power) } }, moves.toSet(), null, {}) { _, _ -> }
        }
        save()
    }
    @Test @Board("C14b-vs-meta-line") fun vsMetaLine() {
        push("Damage line", bar = true, actions = { StepButton(false, "Zoom out", {}); StepButton(true, "Zoom in", {}); Spacer(Modifier.width(8.dp)) }) { VsMetaLinePage(data, ui(), WIDE_UNIT_MAX, {}, none) }
        save()
    }
    @Test @Board("C14c-vs-meta-help") fun vsMetaHelp() {
        push("Vs the meta", VS_META_HELP) { VsMetaPage(data, ui(), none) }
        compose.onNodeWithContentDescription("Help: How to read this").performClick()
        save()
    }
    @Test @Board("C14d-vs-meta-none") fun vsMetaNone() { push("Vs the meta", VS_META_HELP) { VsMetaPage(data, ui(VsMetaRows.NoData), none) }; save() }

    // ---- C15 KO odds ----

    private val inc = defaultInputs(data).defender.copy(speciesId = "incineroar", nature = Nature.IMPISH, sp = Stats(32, 0, 32, 0, 0, 0), item = "sitrusberry", ability = "intimidate", intimidate = false)

    @Test @Board("C15-ko-odds") fun koOdds() {
        val c = defaultInputs(data).copy(defender = inc, field = Field(weather = Weather.RAIN))
        val st = KoOddsState().apply { start(data, PrepStart(prepSetFromCalc(data, c), c)) }
        val rilla = partnerSide(data, emptyList(), "rillaboom").copy(moveId = "fakeout")
        st.edit(1) { it + rilla }
        push("KO odds", KO_ODDS_HELP, bar = true) { KoOddsPage(data, st, { d, i, check -> oddsAnswer(d, i, check) }, {}, {}, { _, _ -> }, { _, _, _ -> }, work = EmptyCoroutineContext) }
        save()
    }

    // ---- C16 Optimize SP ----

    private val threats by lazy { threatSets(usage, data, 20) }
    private val chomp = defaultInputs(data).attacker.copy(nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32), item = "lifeorb", moveId = "earthquake")
    private fun goal(form: GoalForm) = goalDraft(data, chomp, true, threats, form).goal!!
    private val survive = GoalForm(GoalKind.SURVIVE, "kingambit", theirMove = "kowtowcleave", hits = 2, must = true)
    private val ko = GoalForm(GoalKind.KO, "incineroar", hits = 2, must = true)
    private val outspeed = GoalForm(GoalKind.OUTSPEED, "charizardmegay", speed = FoeSpeed.NEUTRAL)
    private val goals by lazy { listOf(survive, ko, outspeed, GoalForm(GoalKind.OUTSPEED, "sneasler", speed = FoeSpeed.HIGHEST)).map(::goal) }
    private val still = object : OptimizerActions {}
    private val useIt: (Int, SpreadPlan) -> UsePlan = { i, _ -> UsePlan.Button("Use plan ${i + 1}") }

    @Test @Board("C16-optimizer") fun optimizer() {
        val answer = spreadAnswer(data, chomp, goals, listOf(Stat.SPE)).let { it.copy(plans = it.plans.take(2)) }
        push("Optimize SP", OPTIMIZER_HELP, bar = true) { OptimizerPage(data, OptimizerUi(chomp, goals, listOf(Stat.SPE), answer), still, useIt) }
        save()
    }
    @Test @Board("C16c-optimizer-start") fun optimizerStart() { push("Optimize SP", OPTIMIZER_HELP) { OptimizerPage(data, OptimizerUi(chomp, goals, listOf(Stat.SPE)), still, useIt) }; save() }
    @Test @Board("C16a-optimizer-add-goal") fun addGoal() {
        push("Optimize SP", OPTIMIZER_HELP) {
            OptimizerPage(data, OptimizerUi(chomp, goals, listOf(Stat.SPE)), still, useIt)
            GoalSheet(data, chomp, true, threats, null, survive, editing = false, {}, {}) {}
        }
        save()
    }
    @Test @Board("C16a2-optimizer-goal-fields") fun goalFields() {
        val none = object : GoalFieldActions {}
        show {
            Column(Modifier.fillMaxSize().padding(start = screenPadding(), end = screenPadding(), top = 8.dp)) {
                GoalFields(data, chomp, threats, null, ko, goalDraft(data, chomp, true, threats, ko), none)
                Spacer(Modifier.height(16.dp)); PixelDivider(); Spacer(Modifier.height(16.dp))
                GoalFields(data, chomp, threats, null, outspeed, goalDraft(data, chomp, true, threats, outspeed), none)
            }
        }
        save()
    }
    @Test @Board("C16b-optimizer-none") fun optimizerNone() {
        val hard = listOf(goal(GoalForm(GoalKind.SURVIVE, "froslassmega", build = FoeBuild.MAX_SPA, theirMove = "icebeam", must = true))) + goals.drop(1)
        val answer = spreadAnswer(data, chomp, hard, listOf(Stat.SPE))
        show { Column(Modifier.fillMaxSize().padding(horizontal = screenPadding())) { PlanList(data, chomp, answer, still, useIt) } }
        save()
    }
}
