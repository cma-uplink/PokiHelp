package app.pokihelp.screenshots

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
import app.pokihelp.feature.meta.TeamsTab
import app.pokihelp.feature.meta.TourFilter
import app.pokihelp.feature.meta.UsageTab
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.SettingsContent
import app.pokihelp.feature.settings.offlineStatus
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamsContent
import app.pokihelp.feature.teams.page.ItemPickerPreview
import app.pokihelp.feature.teams.page.MoveFilters
import app.pokihelp.feature.teams.page.MoveMark
import app.pokihelp.feature.teams.page.MovePickerPreview
import app.pokihelp.feature.teams.page.NaturePickerPreview
import app.pokihelp.feature.teams.page.NoSlotSources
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
    private fun check(content: @Composable () -> Unit) {
        show(content)
        compose.onRoot().checkRoboAccessibility(
            RoborazziATFAccessibilityCheckOptions(
                RoborazziATFAccessibilityChecker(AccessibilityCheckPreset.LATEST, suppressions = notFindings),
                RoborazziATFAccessibilityChecker.CheckLevel.Warning,
            ),
        )
    }

    /**
     * Not findings: text partly scrolled out under a fading edge (ATF marks it itself; the fade is the measured colour), and the
     * Pokémon page's "Moves" tab beside its Usage tab's "Moves" section heading, the same word for the same thing on purpose.
     */
    private val notFindings = object : TypeSafeMatcher<AccessibilityViewCheckResult>() {
        override fun describeTo(description: Description) { description.appendText("text against a scrolling edge, or the Moves tab and heading") }
        override fun matchesSafely(item: AccessibilityViewCheckResult): Boolean {
            val m = item.metadata ?: return false
            return m.getBoolean("KEY_IS_AGAINST_SCROLLABLE_EDGE", false) ||
                (item.accessibilityHierarchyCheck.simpleName == "DuplicateSpeakableTextCheck" && m.getString("KEY_SPEAKABLE_TEXT", "") == "Moves")
        }
    }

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
    @Test fun slotEditor() = check { SlotEditorPage(previewEditorState, 0, object : TeamEditorActions {}, previewTeamData, null, TeamPageNav(), {}, {}, {}, sources = NoSlotSources) }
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
        UsageTab(ScreenFixtures.metaState, RealData.data, rememberLazyListState(), false, {}, {}, "", {}, 0, {}, {})
    }
    @Test fun metaTiers() = check {
        UsageTab(ScreenFixtures.metaState, RealData.data, rememberLazyListState(), false, {}, {}, "", {}, 1, {}, {})
    }
    @Test fun metaTeams() = check {
        TeamsTab(ScreenFixtures.metaState, RealData.data, rememberLazyListState(), false, {}, { _, _ -> }, { _, _ -> }, {}, TourFilter(), {}, {})
    }
    @Test fun metaMovers() = check { MoversTab(ScreenFixtures.metaState, rememberLazyListState(), false, {}, {}) }
    @Test fun home() = check { HomeContent(previewDetailData, HomeUiState(), ScreenFixtures.homePage, {}, onOpenUpdate = {}) }
    @Test fun pokemonUsage() = check { DetailContent(previewDetailState(DetailTab.USAGE), previewDetailData, object : DetailActions {}, {}, {}, {}) }

    private fun team(tab: TeamTab) {
        val analysis = ScreenFixtures.teamAnalysis
        check { TeamPage(previewEditorState, object : TeamEditorActions {}, analysis, tab, {}, canUndo = true) }
    }
}
