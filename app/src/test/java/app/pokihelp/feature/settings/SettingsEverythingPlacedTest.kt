package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsEverythingPlacedTest {
    private val dir = "src/main/java/app/pokihelp/feature/settings/"
    private val screen = File(dir + "SettingsScreen.kt").readText()
    private val src = screen + File(dir + "SettingsRows.kt").readText()
    @Test fun everyRowAndTextStaysOnTheScreen() {
        for (s in listOf(
            "Appearance", "Theme", "Default format", "Doubles", "Singles", "Reduce motion", "Off: animations on. On: no bobbing, count-up or slides",
            "Haptics", "Short taps when you press, switch or pick", "Sounds", "8-bit blips. Follows silent mode", "Mascot", "MASCOT_ROW_SUBTITLE",
            "Offline pictures", "Download now", "status.text", "status.note", "StatusMark(StatusTone.GOOD)", "PixelIcons.download", "PixelIcons.clock",
            "Pro mode", "Denser screens with more numbers. Text and buttons keep their size.",
            "Data version", "Check data", "Checking\u2026", "Check for data update",
            "About", " by 14bit", "aboutLine(", "Updates are only available in release builds", "Check app", "Check for app update",
            "Up to date", " is available", "\"Update now\"", "onOpenUpdate", "onAppCheckAsked()", "UPDATE_HOW_TO", "Try again", "Send feedback or a bug",
            "Opens a GitHub issue in your browser. A problem report adds the app version, Android version and phone model. You check it and send it. Needs a GitHub account.",
            "FeedbackSheet(", "LastCrashRow(", "dataVersionText(", "Terms", "Plain-language terms of use",
            "Privacy", "What the app sends, and to whom", "Alerts", "Backup", "Coming later", "COMING_LATER_LINES",
            "Your saved calcs can't be read, so calcs can't be saved.", "Your settings can't be read, so changes can't be saved.",
            "StartFreshButton(", "creditsItems()", "MaxContentWidth",
            "PixelProgressBar(", "status.progress", "progress.detail", "\"Stop\"", "Stop downloading pictures", "DataCheckRow(", "dataCheckText(",
        )) assertTrue(s, s in src)
    }
    /** Review §19: Appearance, Alerts, Data, About, then Backup; one GitHub row; the data version reads as a date. */
    @Test fun groupsInOrderAndOneFeedbackRow() {
        val order = listOf("Appearance", "Alerts", "Data", "About", "Backup").map { screen.indexOf("SettingsGroup(\"$it\"") }
        assertTrue(order.toString(), order.all { it >= 0 } && order == order.sorted())
        assertFalse("ReportProblemRow" in screen)
        assertTrue(screen.indexOf("SendFeedbackRow(versionName") < screen.indexOf("LastCrashRow("))
        org.junit.Assert.assertEquals("Reg M-D · built 13 Dec", dataVersionText(202612132, "Reg M-D"))
        org.junit.Assert.assertEquals("7 · Reg M-D", dataVersionText(7, "Reg M-D"))
    }
    @Test fun oldPiecesAreGone() {
        for (s in listOf("MaterialTheme.typography", "HorizontalDivider", "DisabledRow", "Credits and licenses", "Open download page", "release.pageUrl")) assertFalse(s, s in screen)
        assertFalse("fun LegalRow" in File(dir + "LegalScreen.kt").readText())
    }
}
