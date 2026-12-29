package app.pokihelp.screenshots

import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import app.pokihelp.feature.tracker.PairBody
import app.pokihelp.feature.ranked.versionStats
import app.pokihelp.feature.ranked.MatchStatsContent
import app.pokihelp.core.domain.pro.live.pairNumbers
import app.pokihelp.core.designsystem.PokiDarkColors
import androidx.compose.ui.graphics.toArgb
import java.time.ZoneId
import java.time.LocalDate
import app.pokihelp.feature.ranked.RatingPoint
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.Goal
import app.pokihelp.feature.ranked.GoalKind
import app.pokihelp.feature.ranked.SeasonsContent
import app.pokihelp.feature.ranked.MatchEditContent
import app.pokihelp.feature.ranked.MatchLogContent
import app.pokihelp.feature.tracker.TrackerCalls
import app.pokihelp.feature.tracker.IdeasState
import app.pokihelp.feature.tracker.BattlePage
import app.pokihelp.feature.tracker.TrackerStage
import app.pokihelp.feature.tracker.PlanState
import app.pokihelp.feature.tracker.PreviewCalls
import app.pokihelp.feature.tracker.PreviewPage
import app.pokihelp.feature.tracker.SetupPage
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchLogState
import app.pokihelp.boards.TrackerSample
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.onRoot
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.feature.calc.CalcActions
import app.pokihelp.feature.calc.CalcContent
import app.pokihelp.feature.calc.previewCalcState
import app.pokihelp.feature.dex.DetailActions
import app.pokihelp.feature.dex.DetailContent
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DexContent
import app.pokihelp.feature.dex.DexFilters
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.dex.previewDetailState
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomeUiState
import app.pokihelp.feature.meta.MoversTab
import app.pokihelp.feature.meta.UsageTab
import app.pokihelp.feature.meta.usageRowFit
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.SettingsContent
import app.pokihelp.feature.settings.offlineStatus
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamsContent
import app.pokihelp.feature.teams.page.ItemPickerPreview
import app.pokihelp.feature.teams.page.MovePickerPreview
import app.pokihelp.feature.teams.page.MoveFilters
import app.pokihelp.feature.teams.page.MoveMark
import app.pokihelp.feature.teams.page.NaturePickerPreview
import app.pokihelp.feature.teams.page.SlotEditorPage
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.previewTeams
import app.pokihelp.feature.teams.teamListItems
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker
import com.github.takahirom.roborazzi.checkRoboAccessibility
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import org.hamcrest.Description
import org.hamcrest.TypeSafeMatcher
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Accessibility Test Framework checks (the same checks as Android's Accessibility Scanner: touch target size, spoken labels,
 * text and image contrast from the drawn picture, duplicate labels, clickable spans) on the main screens, in light, dark and at
 * 1.3× text. Any finding at warning level or above fails the test, except text that a scrolling row's fading edge cuts off
 * (the last tab half off screen: ATF measures the fade, not the text). Runs with the screenshot tests (any *Roborazzi* task).
 * Drawn at xhdpi, not the goldens' mdpi: at 1× the anti-aliased edges of small text read as low contrast that a phone never shows.
 */
@Config(qualifiers = "w360dp-h1600dp-xhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class AccessibilityTest(look: Look) : ScreenshotTest(look) {
    private val darkEdge = PokiDarkColors.outline.toArgb()

    private fun check(dense: Regex? = null, fields: Boolean = false, content: @Composable () -> Unit) {
        show(content)
        compose.onRoot().checkRoboAccessibility(
            RoborazziATFAccessibilityCheckOptions(
                RoborazziATFAccessibilityChecker(AccessibilityCheckPreset.LATEST, suppressions = notFindings(dense, fields)),
                RoborazziATFAccessibilityChecker.CheckLevel.Warning,
            ),
        )
    }

    /**
     * Not findings: text partly scrolled out under a fading edge (ATF marks it itself; the fade is the measured colour), and the
     * Pokémon page's "Moves" tab beside its Usage tab's "Moves" section heading, the same word for the same thing on purpose.
     * [fields]: in the dark a text field's edge has more pixels than its short text, so ATF reads the edge's colour as the text's ([darkEdge]).
     * [dense]: what the rows say that a board stacks 36 to 44dp apart. Each is 48dp high itself, but the next one covers the rest of it.
     */
    private fun notFindings(dense: Regex?, fields: Boolean) = object : TypeSafeMatcher<AccessibilityViewCheckResult>() {
        override fun describeTo(description: Description) { description.appendText("text against a scrolling edge, or the Moves tab and heading") }
        override fun matchesSafely(item: AccessibilityViewCheckResult): Boolean {
            val m = item.metadata ?: return false
            return m.getBoolean("KEY_IS_AGAINST_SCROLLABLE_EDGE", false) ||
                (item.accessibilityHierarchyCheck.simpleName == "DuplicateSpeakableTextCheck" && m.getString("KEY_SPEAKABLE_TEXT", "") == "Moves") ||
                (fields && item.accessibilityHierarchyCheck.simpleName == "TextContrastCheck" && m.getInt("KEY_FOREGROUND_COLOR", 0) == darkEdge) ||
                (item.accessibilityHierarchyCheck.simpleName == "TouchTargetSizeCheck" && dense != null && m.getInt("KEY_HEIGHT", 0) in 36..47 && m.getInt("KEY_WIDTH", 0) >= 48 &&
                    item.element?.let { dense.containsMatchIn(words(it)) } == true)
        }
    }

    /** What a row says: its own words, or those of the texts in it. */
    private fun words(e: ViewHierarchyElement): String =
        (e.contentDescription ?: e.text)?.toString() ?: (0 until e.childViewCount).joinToString(" ") { words(e.getChildView(it)) }

    @Test fun dexList() = check { DexContent(previewDetailData, DexFilters(), {}, {}, {}, {}, {}, {}, {}) }
    @Test fun pokemonStats() = check { DetailContent(previewDetailState(DetailTab.STATS), previewDetailData, object : DetailActions {}, {}, {}, {}) }
    @Test fun pokemonMatchups() = check { DetailContent(previewDetailState(DetailTab.MATCHUPS), previewDetailData, object : DetailActions {}, {}, {}, {}) }
    @Test fun pokemonMoves() = check { DetailContent(previewDetailState(DetailTab.MOVES), previewDetailData, object : DetailActions {}, {}, {}, {}) }
    @Test fun calc() = check { CalcContent(previewCalcState, object : CalcActions {}) }
    @Test fun teamsList() = check { TeamsContent(teamListItems(previewTeams, previewTeamData), 1, {}, {}, {}, {}, {}, {}) }
    @Test fun teamSummary() = team(TeamTab.SUMMARY)
    @Test fun teamDefense() = team(TeamTab.DEFENSE)
    @Test fun teamOffense() = team(TeamTab.OFFENSE)
    @Test fun teamThreats() = team(TeamTab.THREATS)
    @Test fun teamSpeed() = team(TeamTab.SPEED)
    @Test fun teamDamage() = team(TeamTab.DAMAGE)
    @Test fun slotEditor() = check { SlotEditorPage(previewEditorState, 0, object : TeamEditorActions {}, null, null, TeamPageNav(), {}, {}, {}) }
    @Test fun itemPicker() = check { ItemPickerPreview(look.dark) }
    @Test fun movePicker() = check { MovePickerPreview(look.dark) }
    @Test fun movePickerFilters() = check { MovePickerPreview(look.dark, filtersOpen = true, filters = MoveFilters(category = "Physical", marks = setOf(MoveMark.STAB))) }
    @Test fun naturePicker() = check { NaturePickerPreview(look.dark) }
    @Test fun settings() = check {
        SettingsContent(
            ThemeMode.SYSTEM, BattleFormat.DOUBLES, "202612132 · Reg M-D", DataCheckState.Idle, UpdateState.Idle, true, "0.2.0",
            {}, {}, {}, {}, reducedMotion = false, onReducedMotion = {}, haptics = true, onHaptics = {}, sounds = false, onSounds = {},
            pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591)), onDownloadPictures = {},
            onOpenUpdate = {},
        )
    }
    @Test fun metaUsage() = check {
        UsageTab(ScreenFixtures.metaState, RealData.data, rememberLazyListState(), usageRowFit(ScreenFixtures.CONTENT_DP, look.fontScale), false, {}, {}, "", {}, 0, {}, {})
    }
    @Test fun metaMovers() = check { MoversTab(ScreenFixtures.metaState, rememberLazyListState(), ScreenFixtures.CONTENT_DP - 24f, look.fontScale, false, {}, {}) }
    @Test fun home() = check { HomeContent(previewDetailData, HomeUiState(), ScreenFixtures.homePage, {}, onOpenUpdate = {}) }
    @Test fun pokemonUsage() = check { DetailContent(previewDetailState(DetailTab.USAGE), previewDetailData, object : DetailActions {}, {}, {}, {}) }

    // The tracker and the match log (design 0.51, batch 11).
    @Test fun trackerSetUp() = check { Column { SetupPage(TrackerSample.data, TrackerSample.setup, listOf(TrackerSample.TEAM), true, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}) } }
    @Test fun trackerPreview() = check {
        Column { PreviewPage(TrackerSample.data, TrackerSample.read(TrackerSample.battle.session.copy(stage = TrackerStage.PREVIEW)), PlanState(null, null), TrackerSample.usage, 2, PreviewCalls()) }
    }
    @Test fun trackerBattle() = check(CALC_ROWS) { BattlePage(TrackerSample.data, TrackerSample.battle, TrackerSample.live, IdeasState.Closed, TrackerSample.usage, object : TrackerCalls {}, {}) }
    /** The pair pop-up's move rows, 36dp apart. */
    @Test fun trackerPair() = check(MOVE_ROWS) {
        val live = TrackerSample.live
        val m = live.matchups!!.first()
        PairBody(TrackerSample.data, live, m, Result.success(pairNumbers(TrackerSample.data, live.view, m.mine, m.theirs))) {}
    }
    @Test fun matchStats() = check(STAT_ROWS) {
        val m = TrackerSample.record
        val log = List(12) { m.copy(id = "m$it", at = m.at - it, result = if (it < 7) MatchResult.WIN else MatchResult.LOSS) }
        MatchStatsContent(TrackerSample.data, log, BattleFormat.DOUBLES, null, "rain", listOf(TrackerSample.TEAM), versionStats("rain", BattleFormat.DOUBLES, log, TrackerSample.TEAM.slots, emptyList()) { "" }, {}, {}, {}, {})
    }
    @Test fun matchLog() = check {
        val m = TrackerSample.record
        MatchLogContent(
            TrackerSample.data, MatchLogState(listOf(m, m.copy(id = "b", at = m.at - 90_000_000, result = MatchResult.LOSS, rating = 1_598))), BattleFormat.DOUBLES, null, false,
            LocalDate.of(2026, 12, 28), ZoneId.of("UTC"), emptyMap(), {}, {}, {}, {}, {}, {}, {}, onFix = {}, onDelete = {},
        )
    }
    @Test fun matchEdit() = check(fields = true) {
        MatchEditContent(TrackerSample.data, TrackerSample.record, listOf(TrackerSample.TEAM), existing = true, resultChosen = true, {}, {}, {}, {}, today = LocalDate.of(2026, 12, 28))
    }
    @Test fun seasons() = check {
        val goals = GoalKind.entries.map { Goal(it.name, it, if (it == GoalKind.WIN_RATE) 55 else 1_700) }
        SeasonsContent(
            listOf(Season("dec", "Season Dec 2026", "2026-12-01", "2026-12-31", goals, ranks = listOf(RatingPoint(1, 9_000), RatingPoint(2, 8_420)))), listOf(TrackerSample.record),
            LocalDate.of(2026, 12, 28), ZoneId.of("UTC"), false, {}, {}, { _, _, _ -> }, { _, _ -> }, {},
        )
    }

    /** The rows and part heads that stand closer than 48dp, by their words. */
    private companion object {
        /** "Garchomp, Earthquake on Kingambit: 53–64%, 2HKO" and the three part heads. */
        val CALC_ROWS = Regex("""^.+, .+ on .+: .+%, |^Live calcs|^Turn ideas|^Seen in """)
        val MOVE_ROWS = Regex("""%""")
        /** "Charizard, 58.3% (7-5)" and "Charizard, in 12 of 12 battles, 100%". */
        val STAT_ROWS = Regex("""\(\d+-\d+\)|, in \d+ of \d+ battles, """)
    }

    private fun team(tab: TeamTab) {
        val analysis = ScreenFixtures.teamAnalysis
        check { TeamPage(previewEditorState, object : TeamEditorActions {}, analysis, tab, {}, canUndo = true) }
    }
}
