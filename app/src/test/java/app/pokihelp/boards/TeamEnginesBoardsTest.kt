package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFill
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.HeldBack
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.TeamGap
import app.pokihelp.core.domain.brain.checkGaps
import app.pokihelp.core.domain.brain.fitPreview
import app.pokihelp.core.domain.brain.wholeFit
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.DontSuggest
import app.pokihelp.feature.settings.DontSuggestHost
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.settings.SuggestionsForTeam
import app.pokihelp.feature.settings.THIS_TEAM
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.SuggestSheet
import app.pokihelp.feature.teams.brainui.SuggestionRow
import app.pokihelp.feature.teams.brainui.TICK_FIRST
import app.pokihelp.feature.teams.brainui.WhyNotRow
import app.pokihelp.feature.teams.brainui.suggestedRows
import app.pokihelp.feature.teams.page.CORES_TITLE
import app.pokihelp.feature.teams.page.FIT_ALL
import app.pokihelp.feature.teams.page.FitPreviewSheet
import app.pokihelp.feature.teams.page.GapsSheet
import app.pokihelp.feature.teams.page.GapsUi
import app.pokihelp.feature.teams.page.IMPROVE_FAILED
import app.pokihelp.feature.teams.page.IMPROVE_TITLE
import app.pokihelp.feature.teams.page.ImproveBody
import app.pokihelp.feature.teams.page.ImproveSheet
import app.pokihelp.feature.teams.page.OptimizePage
import app.pokihelp.feature.teams.page.OptimizeSetupDialog
import app.pokihelp.feature.teams.page.ProvenCoresBody
import app.pokihelp.feature.teams.page.WholeFitRun
import app.pokihelp.feature.teams.page.WholeFitSheet
import app.pokihelp.feature.teams.page.coresSource
import app.pokihelp.feature.teams.page.pays
import app.pokihelp.feature.teams.page.shownGaps
import app.pokihelp.feature.teams.page.styleCores
import app.pokihelp.ui.BarTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Test

/** The team engines, part one (batch 7a): Check gaps, Improve team, Fit whole team, Optimize vs meta, the score details, Suggest a Pokémon, proven cores and Don't suggest. The answers are the app's own engines' on the fixture team; samples only for the states a search ends in. */
class TeamEnginesBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val e = EngineFixtures

    /** [sheet] over the team page, which keeps still. */
    private fun over(sheet: @Composable () -> Unit) = show { CompositionLocalProvider(LocalInspectionMode provides true) { TeamPageBoard(); sheet() } }
    private fun ready(text: String) = compose.waitUntil(240_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Composable private fun Gaps(ui: GapsUi, step: Pair<Int, Int>? = null, open: String? = null) = GapsSheet(ui, step, f.brain, f.data, f.rain, {}, { true }, {}, {}, startOpen = open)
    @Test @Board("B1-check-gaps") fun gaps() { over { Gaps(GapsUi.Done(e.gaps.copy(gaps = e.gaps.gaps.take(6)), false)) }; save() }
    @Test @Board("B1a-check-gaps-open") fun gapsOpen() {
        val shown = shownGaps(e.gaps)
        val at = shown.firstOrNull { g -> g.fixes.firstOrNull()?.kind != FixKind.SWAP && g.fixes.any(::pays) } ?: shown.first { it.fixes.any(::pays) }
        over { Gaps(GapsUi.Done(e.gaps.copy(gaps = e.gaps.gaps.filter { it.key == at.key || it in e.gaps.gaps.take(3) }), false), open = at.key) }
        compose.waitUntil(60_000) { compose.onAllNodesWithContentDescription(" to ", substring = true).fetchSemanticsNodes().isNotEmpty() }
        save()
    }
    @Test @Board("B1b-check-gaps-searching") fun gapsSearching() { over { Gaps(GapsUi.Working, 11 to 20) }; save() }
    @Test @Board("B1c-check-gaps-none") fun gapsNone() { over { Gaps(GapsUi.Done(GapReport(92.0, emptyList()), false)) }; save() }
    @Test @Board("B1d-check-gaps-no-fix") fun gapsNoFix() { over { Gaps(GapsUi.Done(GapReport(80.0, listOf(TeamGap("threat:sneasler", "No answer to Sneasler", 4.0, emptyList()))), false), open = "threat:sneasler") }; save() }
    @Test @Board("B1e-check-gaps-timeout") fun gapsTimeout() {
        val g = shownGaps(e.gaps).first { it.fixes.any(::pays) }.copy(stage = GapStage.SWAPS)
        over { Gaps(GapsUi.Done(GapReport(80.0, listOf(g), timedOut = true), false)) }
        save()
    }

    private fun improve() { over { ImproveSheet(f.brain, f.data, f.rain, "Rain Balance", { true }, {}) }; ready("Why not this one?"); save() }
    @Test @Board("B2-improve-team") fun improveTeam() = improve()
    @Test @Board("B2-improve-team-font-1.3") fun improveTeamLarge() = improve()
    @Test @Board("B2a-improve-team-searching") fun improveSearching() { over { ImproveSheet(f.brain, f.data, f.rain, "Rain Balance", { true }, {}) }; ready("Trying "); save() }

    @Composable private fun Improved(r: Improvement) = PixelBottomSheet({}, title = IMPROVE_TITLE) {
        EngineSheetBody(bottom = { EngineApply({}, blocked = TICK_FIRST) }) { ImproveBody(r, emptySet(), emptySet(), r.after, null, { _, _ -> }, { _, _ -> }, {}) { WhyNotRow(f.brain, f.data, f.rain, null, emptySet()) {}; PixelDivider() } }
    }
    @Test @Board("B2b-improve-team-none") fun improveNone() { over { Improved(e.top) }; save() }
    @Test @Board("B2c-improve-team-timeout") fun improveTimeout() { over { Improved(e.top.copy(changes = listOf(e.swap), after = 94.8, timedOut = true)) }; save() }
    @Test @Board("B2d-improve-team-cannot-run") fun improveFailed() { over { PixelBottomSheet({}, title = IMPROVE_TITLE) { EngineSheetBody { EngineFailed(IMPROVE_FAILED, {}) } } }; save() }

    @Test @Board("B3-fit-team") fun fitTeam() { over { FitPreviewSheet(e.fit, f.data, FIT_ALL, f.brain, {}, {}) }; save() }
    @Test @Board("B3a-fit-one") fun fitOne() {
        val m = e.fit.members.maxBy { it.changes.size }
        val one = e.fit.copy(members = listOf(m), unchanged = emptyList(), after = e.fit.before + (m.gain ?: 0.0))
        over { FitPreviewSheet(one, f.data, "Fit ${m.name}", f.brain, {}, {}) }
        save()
    }
    @Test @Board("B3b-fit-progress") fun fitProgress() {
        val scope = CoroutineScope(Dispatchers.Default)
        val run = WholeFitRun(scope, Dispatchers.IO, fit = { _, _, on, cancel, _ -> on(3, 6); while (true) { cancel(); Thread.sleep(20) }; @Suppress("UNREACHABLE_CODE") null })
        over { WholeFitSheet(run, f.data, f.brain, {}, {}) }
        run.start(f.brain, f.rain) { f.rain }
        ready("Fitting 3 of 6")
        save()
        run.cancel(); scope.cancel()
    }

    private fun setup() {
        over { OptimizeSetupDialog(f.data, f.rain, 20, {}, {}) { _, _ -> } }
        compose.onNodeWithContentDescription("Garchomp's role", substring = true).performClick()
        compose.onNodeWithText("Hyper offense").performClick()
    }
    @Test @Board("B4-optimize-setup") fun optimizeSetup() { setup(); save() }
    @Test @Board("B4a-optimize-role") fun optimizeRole() {
        setup()
        compose.onNodeWithContentDescription("Garchomp's role", substring = true).performClick()
        compose.onNodeWithText("Keep my moves").performClick()
        save()
    }

    private fun preview() {
        show { Column { Box(Modifier.weight(1f)) { OptimizePage(e.optimize, f.data, { t -> f.brain.score(t).total }, {}, {}) }; BottomBar(BarTab.Teams) } }
        ready("Team score")
    }
    @Test @Board("B5-optimize-preview") fun optimizePreview() { preview(); save() }
    @Test @Board("B5a-optimize-preview-survives") fun optimizeSurvives() { preview(); compose.onNodeWithText("Survives").performClick(); save() }

    @Test @Board("B13-score-details") fun scoreDetails() {
        show { TeamPageBoard() }
        compose.onAllNodesWithContentDescription("Weakest:", substring = true).onFirst().performClick()
        ready("Score details")
        save()
    }

    @Test @Board("B14-suggest") fun suggest() { over { SuggestSheet(Load.Ready(e.fill), f.brain, f.data, e.five, 4, {}, {}, {}) }; save() }

    @Test @Board("B15-proven-cores") fun provenCores() {
        over { PickerDialog(CORES_TITLE, {}) { ProvenCoresBody(e.cores, coresSource(MetaBrainFixture.tournaments, f.data), f.data) {} } }
        compose.onAllNodesWithText("Counted in", substring = true).onFirst().performClick()
        save()
    }

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val dont = DontSuggest(BlocksStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), scope)
    private val incineroar = BlockTarget(BlockKind.POKEMON, "incineroar", "Incineroar")
    @After fun stop() = scope.cancel()

    @Composable private fun Here(content: @Composable () -> Unit) = CompositionLocalProvider(LocalDontSuggest provides dont) { SuggestionsForTeam("rain"); content() }
    @Test @Board("B16-dont-suggest") fun dontSuggest() { over { Here { DontSuggestHost(dont, BlocksState(emptyList())) } }; compose.runOnIdle { dont.ask(listOf(incineroar)) }; save() }
    @Test @Board("B16a-dont-suggest-done") fun dontSuggestDone() {
        show {
            Here {
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp).padding(top = 4.dp)) { suggestedRows(e.fill, f.data).first.take(2).forEach { SuggestionRow(it, f.data, true) {}; PixelDivider() } }
                    BottomBar(BarTab.Teams)
                }
                DontSuggestHost(dont, BlocksState(emptyList()))
            }
        }
        compose.runOnIdle { dont.choose(incineroar, THIS_TEAM, "rain") }
        save()
    }
}

/** What the engines find for the fixture team, worked out once a run. */
internal object EngineFixtures {
    private val f = TeamFixtures
    val gaps by lazy { checkGaps(f.brain, f.rain, budgetMs = 120_000) }
    val fit by lazy { fitPreview(f.brain, f.rain, wholeFit(f.brain, f.rain)!!.slots) }
    val five = f.rain.mapIndexed { i, s -> if (i == 4) TeamSlot() else s }
    /** Some of them marked as owned, so both parts of the sheet show. */
    val fill by lazy {
        val all = f.brain.fillGaps(five).let { it.owned + it.notOwned }.sortedByDescending { it.gain }
        val mine = all.filterIndexed { i, _ -> i % 3 == 0 }
        GapFill(mine.map { it.copy(candidate = it.candidate.copy(owned = true)) }, all - mine.toSet(), mine.size)
    }
    val optimize by lazy {
        optimizeTeam(
            f.data, f.rain, (0..5).associateWith { if (it == 3) RoleChoice.OFFENSE else RoleChoice.AUTO }, OptimizeFixtures.top(20), chooseMoves = (0..5).toSet(),
            usageOf = { s -> f.brain.builds.usageOf(s) }, teamScore = { t -> f.brain.score(t).total },
        )
    }
    val cores by lazy { styleCores(MetaBrainFixture.tournaments, f.data) }

    private fun change(slot: Int, from: String, to: String, reason: String, gain: Double, source: String) = Change(slot, ChangeKind.SWAP, "Slot ${slot + 1}", from, to, reason, gain, source) { it }
    val swap = change(5, "Primarina", "Swampert", "Beats their Sylveon: 2HKO with Wave Crash\nBeats their Kingambit: 2HKO with High Horsepower\nLoses: their Whimsicott (it 2HKOs Swampert)", 2.7, "Live rank #45")
    val top = Improvement(
        92.1, 92.1, emptyList(), options = listOf(change(2, "Grimmsnarl", "Raichu", "Beats their Pelipper: OHKO with Volt Tackle\nLoses: their Sneasler (its Close Combat OHKOs Raichu)", -0.4, "Live rank #14")),
        heldBack = listOf(HeldBack(Part.THREATS, "Their Rillaboom beats 4 of your 6", 3.87, movable = true)),
    )
}
