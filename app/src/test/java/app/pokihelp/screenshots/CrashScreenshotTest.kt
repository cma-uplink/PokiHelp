package app.pokihelp.screenshots

import app.pokihelp.core.crash.CrashNoticeBody
import app.pokihelp.core.crash.CrashReportStep
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import org.junit.Test

/** The one-time pop-up after a crash, drawn inline in its dialog tile (as the update dialog's previews do). */
class CrashScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun crashNotice() = snap("crash_notice") { PixelDialogSurface { CrashNoticeBody(onReport = {}, onLater = {}) } }
    @Test fun crashReport() = snap("crash_report") { PixelDialogSurface { CrashReportStep(onOpen = {}, onLater = {}) } }
}
