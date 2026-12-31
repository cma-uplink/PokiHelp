package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Alerts group (0.18.0): four switches, off by default, the permission flow, and the "why" row. */
class SettingsAlertsPlacedTest {
    private val dir = "src/main/java/app/pokihelp/feature/settings/"
    private val screen = File(dir + "SettingsScreen.kt").readText()
    private val vm = File(dir + "SettingsViewModel.kt").readText()

    @Test fun theGroupHoldsTheFourSwitchesWithTheirWords() {
        for (s in listOf(
            "Alerts(\"Alerts\"", "\"New version\"", "When a new \${AppIdentity.APP_NAME} is out", "\"New regulation\"", "When one starts, and which of your teams need a change",
            "\"Watchlist\"", "Big rank moves of Pokémon you follow, plus a Monday summary", "\"Team alerts\"", "When a new top threat beats one of your teams",
            "Watchlist: your favorites and team Pokémon.",
        )) assertTrue(s, s in screen)
    }

    @Test fun everySwitchDefaultsOffOnTheScreen() {
        for (k in listOf("notifyUpdate", "notifyRegulation", "notifyWatchlist", "notifyTeams", "notifyCodes")) {
            assertTrue(k, "val $k by vm.prefs.$k.collectAsStateWithLifecycle(false)" in screen)
        }
    }

    @Test fun thePermissionIsAskedWhenTheFirstSwitchGoesOn() {
        assertTrue("Manifest.permission.POST_NOTIFICATIONS" in screen)
        assertTrue("Notifier.needsPermission(context) -> { asking = kind.name; permission.launch" in screen)
        // Denied or blocked: the switch keeps the choice, and the first row says that nothing arrives, with the way to change it.
        assertTrue("denied = !(granted && canNotify)" in screen && "else -> { denied = true; apply(kind, true) }" in screen)
        assertTrue("Notifications are off" in screen && "Allow them in Android" in screen && "Open settings" in screen && "Notifier.openSettings(context)" in screen)
        // Back from system settings the state is read again.
        assertTrue("LifecycleResumeEffect" in screen)
    }

    @Test fun switchesFollowTheJobThroughTheViewModel() {
        for (s in listOf("fun setNotifyUpdate", "fun setNotifyRegulation", "fun setNotifyWatchlist", "fun setNotifyTeams", "fun setNotifyCodes", "syncNotifyJobs()")) assertTrue(s, s in vm)
    }

    @Test fun theNoteIsAccurateAndAlertSwitchesLiveInTheirOwnBackupExcludedFile() {
        assertTrue("Alerts: checked about every 12 hours, with little data." in screen)
        assertFalse("fetch only" in screen)
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue("@xml/data_extraction_rules" in manifest && "@xml/backup_rules" in manifest)
        for (f in listOf("backup_rules", "data_extraction_rules")) assertTrue(File("src/main/res/xml/$f.xml").readText().contains("datastore/alerts.preferences_pb"))
        assertTrue("alertsDataStore" in File("src/main/java/app/pokihelp/AppContainer.kt").readText())
    }

    @Test fun rowsKeepFortyEightDpTargetsAndPlainWords() {
        val rows = File(dir + "SettingsRows.kt").readText()
        assertTrue("SettingsLine(" in rows) // the shared row is 48dp high
        assertFalse("MaterialTheme.typography" in screen)
    }
}
