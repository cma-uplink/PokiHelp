package app.pokihelp.screenshots

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.PokiHelpTheme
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
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.SettingsContent
import app.pokihelp.feature.settings.offlineStatus
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamsContent
import app.pokihelp.feature.teams.page.NoSlotSources
import app.pokihelp.feature.teams.page.SlotEditorPage
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.previewTeams
import app.pokihelp.feature.teams.teamListItems
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The key screens at 2× text (the largest Android offers): each must draw without a crash. The pictures go to
 * build/outputs/roborazzi/font2x for a look by eye; they are not goldens, so a wording change never fails here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = Application::class)
class LargeTextSpotCheckTest {
    @get:Rule val compose = createComposeRule()

    private fun at2x(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f), LocalInspectionMode provides true) {
                PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { content() } }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/font2x/$name.png", RoborazziOptions(taskType = RoborazziTaskType.Record))
    }

    @Test fun dex() = at2x("dex") { DexContent(previewDetailData, DexFilters(), {}, {}, {}, {}, {}, {}, {}) }
    @Test fun pokemon() = at2x("pokemon") { DetailContent(previewDetailState(DetailTab.STATS), previewDetailData, object : DetailActions {}, {}, {}, {}) }
    @Test fun calc() = at2x("calc") { CalcContent(previewCalcState, object : CalcActions {}) }
    @Test fun teams() = at2x("teams") { TeamsContent(teamListItems(previewTeams, previewTeamData), 1, {}, {}, {}, {}, {}, {}) }
    @Test fun teamSummary() = team(TeamTab.SUMMARY)
    @Test fun teamSpeed() = team(TeamTab.SPEED)
    @Test fun teamDamage() = team(TeamTab.DAMAGE)
    @Test fun slotEditor() = at2x("slot_editor") { SlotEditorPage(previewEditorState, 0, object : TeamEditorActions {}, previewTeamData, null, TeamPageNav(), {}, {}, {}, sources = NoSlotSources) }
    @Test fun settings() = at2x("settings") {
        SettingsContent(
            ThemeMode.SYSTEM, BattleFormat.DOUBLES, "202612132 · Reg M-D", DataCheckState.Idle, UpdateState.Idle, true, "0.2.0",
            {}, {}, {}, {}, reducedMotion = false, onReducedMotion = {}, haptics = true, onHaptics = {}, sounds = false, onSounds = {},
            pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591)), onDownloadPictures = {},
            onOpenUpdate = {},
        )
    }

    private fun team(tab: TeamTab) {
        val analysis = ScreenFixtures.teamAnalysis
        at2x("team_${tab.name.lowercase()}") { TeamPage(previewEditorState, object : TeamEditorActions {}, analysis, tab, {}, canUndo = true) }
    }
}
