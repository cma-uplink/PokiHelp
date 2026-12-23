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
            "Offline pictures", "Download now", "status.text", "status.note", "PixelIcons.check", "PixelIcons.download", "PixelIcons.clock",
            "Pro mode", "Denser screens with more numbers. Text and buttons keep their size.", "Showdown name", "Your name on Showdown",
            "Your name on Showdown, to find your side in replays", "Data version", "Check data", "Checking\u2026", "Check for data update",
            "About", " by 14bit", "aboutLine(", "Updates are only available in release builds", "Check app", "Check for app update",
            "Up to date", " is available", "\"Update now\"", "onOpenUpdate", "onAppCheckAsked()", "UPDATE_HOW_TO", "Retry", "Report a problem",
            "Opens a GitHub issue in your browser with the app version, Android version and phone model. You check it and send it. Needs a GitHub account.",
            "Report bug", "No browser found. The report link is copied: paste it into a browser.", "Terms", "Plain-language terms of use",
            "Privacy", "What the app sends, and to whom", "Alerts", "Backup", "Coming later", "COMING_LATER_LINES",
            "Your saved calcs can't be read, so calcs can't be saved.", "Your settings can't be read, so changes can't be saved.",
            "StartFreshButton(", "creditsItems()", "MaxContentWidth",
            "PixelProgressBar(", "status.progress", "progress.detail", "\"Stop\"", "Stop downloading pictures", "DataCheckRow(", "dataCheckText(",
        )) assertTrue(s, s in src)
    }
    @Test fun oldPiecesAreGone() {
        for (s in listOf("MaterialTheme.typography", "HorizontalDivider", "DisabledRow", "Credits and licenses", "Open download page", "release.pageUrl")) assertFalse(s, s in screen)
        assertFalse("fun LegalRow" in File(dir + "LegalScreen.kt").readText())
    }
}
