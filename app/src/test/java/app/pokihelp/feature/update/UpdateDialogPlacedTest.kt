package app.pokihelp.feature.update

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the update dialog lives and when it may open (spec 3); the state mapping itself is [UpdateDialogStateTest]. */
class UpdateDialogPlacedTest {
    private fun read(path: String) = File("src/main/java/app/pokihelp/$path").readText().replace("\r\n", "\n")
    private val app = read("ui/PokiHelpAppUi.kt")
    private val host = read("feature/update/UpdateDialogHost.kt")
    private val dialog = read("feature/update/UpdateDialog.kt")

    @Test fun hostedOnceAboveTheAppNeverOverFirstRunAndOnlyWithData() {
        assertEquals(1, Regex("""UpdateDialogHost\(""").findAll(app).count())
        assertTrue("if (!firstRun) UpdateDialogHost(container.updates, container.apkUpdater, prefs, updateRequests, dataReady = dataState is DataState.Ready)" in app)
        // The Home card and Settings open the same dialog; Settings' "Check app" opens it when an update is found.
        assertEquals(2, Regex("""onOpenUpdate = updateRequests::show""").findAll(app).count())
        assertTrue("onAppCheckAsked = { updateRequests.checkAsked = true }" in app)
    }

    @Test fun opensOnItsOwnAtMostOncePerLaunchAndOnlyWhenDue() {
        val auto = host.substringAfter("LaunchedEffect(dataReady, available, answers) {").substringBefore("\n    }\n")
        assertTrue("answers ?: return@LaunchedEffect" in auto)
        assertTrue("if (!dataReady || requests.shownThisLaunch) return@LaunchedEffect" in auto)
        assertTrue("shouldShowUpdateDialog(" in auto)
        assertTrue("rememberSaveable(saver = UpdateDialogRequests.Saver)" in host)
    }

    @Test fun permissionIsReadAgainOnResume() {
        val resume = host.substringAfter("LifecycleResumeEffect(updater) {").substringBefore("onPauseOrDispose")
        assertTrue("canInstall = canInstallUpdates(context)" in resume)
        assertTrue("installPermissionIntent(context)" in host)
    }

    @Test fun neverSendsPeopleToGitHubExceptTheReleasePageFallback() {
        assertFalse("apkUrl" in host || "apkUrl" in dialog)
        assertTrue("isTrustedReleaseUrl(r.pageUrl)" in host)
    }

    @Test fun onlyTheGoldActionUsesThePrimaryStyle() {
        // PixelButton defaults to Primary (gold): every other button in the dialog must say Secondary.
        val calls = Regex("""PixelButton\(([^\n]*)""").findAll(dialog).map { it.groupValues[1] }.toList()
        assertTrue(calls.size >= 10)
        for (c in calls) assertTrue(c, c.startsWith("gold!!") || "PixelButtonStyle.Secondary" in c)
        assertFalse("PixelButtonStyle.Primary" in dialog)
    }
}
