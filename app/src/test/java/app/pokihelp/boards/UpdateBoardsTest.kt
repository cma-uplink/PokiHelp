package app.pokihelp.boards

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import app.pokihelp.core.crash.CrashNoticeBody
import app.pokihelp.core.crash.CrashReportStep
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateRun
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.feature.home.HomeContent
import app.pokihelp.feature.home.HomeUiState
import app.pokihelp.feature.update.UpdateDialog
import app.pokihelp.feature.update.UpdateDialogActions
import app.pokihelp.feature.update.UpdateDialogState
import app.pokihelp.feature.update.updateDialogState
import app.pokihelp.ui.BarTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Batch 1: the update pop-up's five states and the pop-up after a crash, over Home. */
class UpdateBoardsTest(look: String) : BoardTest(look) {
    private val f = HomeFixtures
    private val release = AppRelease("0.51.0", 5100, "## New\n- Learn from my games\n- Don’t suggest list\n- Fix what beat you\n- More", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.51.0", apkSize = 4_600_000)
    private val actions = UpdateDialogActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun overHome(popUp: @Composable () -> Unit) = board {
        TabPage(BarTab.Home, newsDot = true) { HomeContent(f.data, HomeUiState(UpdateState.Idle), f.page.copy(battle = null, season = null, meta = f.smogon), {}, onOpenUpdate = {}) }
        popUp()
    }
    private fun update(state: UpdateDialogState) = overHome { UpdateDialog(release, { state }, actions) }

    @Test @Board("H7a-update-available") fun available() = update(UpdateDialogState.Offer)
    @Test @Board("H7b-update-downloading") fun loading() = update(updateDialogState(UpdateRun.Downloading(2_900_000, 4_600_000), canInstall = true))
    @Test @Board("H7c-update-ready") fun ready() = update(UpdateDialogState.Ready)
    @Test @Board("H7d-update-permission") fun permission() = update(UpdateDialogState.NeedsPermission)
    @Test @Board("H7e-update-failed") fun failed() = update(UpdateDialogState.Failed("The download stopped. Check your connection and try again.", canRetry = true))
    @Test @Board("H8-crash-notice") fun crash() = overHome { PixelDialog({}) { CrashNoticeBody({}, {}) } }
    @Test @Board("H8-crash-notice", extra = "report") fun crashReport() = overHome { PixelDialog({}) { CrashReportStep({}, {}) } }
    @Test @Board("H8-crash-notice", extra = "report-320-font-1.3", width = 320, font = 1.3f) fun crashReportNarrow() = overHome { PixelDialog({}) { CrashReportStep({}, {}) } }

    /** The widest progress text beside the big number, with large text: both on one line, neither cut. */
    private fun widest() {
        overHome { UpdateDialog(release, { updateDialogState(UpdateRun.Downloading(188_800_000, 188_800_000), canInstall = true) }, actions) }
        for (text in listOf("100%", "188.8 of 188.8 MB")) {
            val laid = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(laid) }
            assertEquals(text, 1, laid.single().lineCount)
            assertFalse(text, laid.single().isLineEllipsized(0))
        }
    }
    @Test @Board("H7b-update-downloading", extra = "widest-font-1.3", font = 1.3f) fun widestLargeText() = widest()
    @Test @Board("H7b-update-downloading", extra = "widest-320-font-1.3", width = 320, font = 1.3f) fun widestNarrow() = widest()
}
