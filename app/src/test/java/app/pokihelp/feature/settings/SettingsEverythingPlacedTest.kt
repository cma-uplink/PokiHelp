package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertEquals

class SettingsEverythingPlacedTest {
    private val dir = "src/main/java/app/pokihelp/feature/settings/"
    private val screen = File(dir + "SettingsScreen.kt").readText()
    private val src = screen + File(dir + "SettingsRows.kt").readText()
    @Test fun everyRowAndTextStaysOnTheScreen() {
        for (s in listOf(
            "Appearance", "Theme", "Default format", "Doubles", "Singles", "Reduce motion", "No bobbing, count-up or slides",
            "Haptics", "Short taps when you press, switch or pick", "Sounds", "8-bit blips. Follows silent mode", "Mascot",
            "Offline pictures", "\"Download\"", "status.text", "Pro mode", "Denser screens, more numbers", "text and buttons keep their size",
            "Data version", "Check data", "Checking…", "Check for data update", "\"Load\"",
            "About", " by 14bit", "aboutLine(", "Updates are only available in release builds", "Check app", "Check for app update",
            "Up to date", " is available", "\"Update now\"", "onOpenUpdate", "onAppCheckAsked()", "Try again", "Send feedback or a bug", "SHOW_TOUR_AGAIN",
            "FeedbackSheet(", "LAST_CRASH_TITLE", "dataVersionText(", "Terms", "Plain-language terms of use", "Privacy", "What the app sends, and to whom", "CREDITS_TITLE",
            "Alerts", "Backup", "Save or restore your teams", "DATA_STATUS_TITLE", "DONT_SUGGEST",
            "Your saved calcs can't be read, so calcs can't be saved.", "Your settings can't be read, so changes can't be saved.", "StartFreshButton(",
            "PixelProgressBar(", "status.progress", "\"Stop\"", "Stop downloading pictures",
        )) assertTrue(s, s in src)
    }

    @Test fun groupsInTheDesignsOrder() = assertEquals(listOf("Appearance", "Suggestions", "Alerts", "Data", "About"), SettingsSection.entries.map { it.title })

    @Test fun theDataVersionReadsAsADate() {
        assertEquals("Reg M-D · built 13 Dec", dataVersionText(202612132, "Reg M-D"))
        assertEquals("7 · Reg M-D", dataVersionText(7, "Reg M-D"))
    }

    /** Z6: at most five short lines. What a report opens and sends stands beside its button instead. */
    @Test fun theHelpIsShortAndTheReportSaysWhereItGoes() {
        assertTrue(SETTINGS_HELP.lines.size <= 5 && SETTINGS_HELP.lines.all { it.length <= 100 })
        for (s in listOf("public GitHub issue", "You send it there", "GitHub account", "Android version and phone model")) assertTrue(s, s in FEEDBACK_CAPTION)
        for (s in listOf("Kept on this phone", "public GitHub issue", "You send it there")) assertTrue(s, s in LAST_CRASH_CAPTION)
    }

    @Test fun oldPiecesAreGone() {
        for (s in listOf("MaterialTheme.typography", "HorizontalDivider", "DisabledRow", "Credits and licenses", "Open download page", "release.pageUrl")) assertFalse(s, s in screen)
    }
}
