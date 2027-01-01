package app.pokihelp.feature.update

import androidx.compose.runtime.saveable.SaverScope
import app.pokihelp.core.data.update.AppRelease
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
        // Not while the tour question is open either.
        // Wave 3: and only once the crash pop-up is out of the way (it comes first on the same launch).
        assertTrue("if (!firstRun) UpdateDialogHost(container.updates, container.apkUpdater, container.downloadNotice, prefs, updateRequests, dataReady = dataState is DataState.Ready && !guide.running && !askGuide && app.pokihelp.core.crash.updateDialogMayOpen(crashNotice))" in app)
        // The Home card and Settings open the same dialog; Settings' "Check app" opens it when an update is found.
        assertEquals(2, Regex("""onOpenUpdate = updateRequests::show""").findAll(app).count())
        assertTrue("onAppCheckAsked = { updateRequests.checkAsked = true }" in app)
    }

    @Test fun opensOnItsOwnAtMostOncePerLaunchAndOnlyWhenDue() {
        val auto = host.substringAfter("LaunchedEffect(dataReady, available, answers) {").substringBefore("\n    }\n")
        assertTrue("answers ?: return@LaunchedEffect" in auto)
        assertTrue("if (!dataReady || requests.shownThisLaunch) return@LaunchedEffect" in auto)
        assertTrue("shouldShowUpdateDialog(" in auto)
        // The quiet download comes first, only on a network that does not count data, and an opened pop-up is not opened twice.
        assertTrue(auto.indexOf("startQuietly(r, fetch = free)") in 0 until auto.indexOf("shouldShowUpdateDialog("))
        assertTrue("if (requests.shownThisLaunch) return@LaunchedEffect // opened by hand" in auto)
        // 0.76.1: on Wi-Fi it opens over the running download instead of after it.
        assertTrue("withTimeoutOrNull(if (free) READY_FILE_MS" in auto)
        assertTrue("controller.recheck()" in host.substringAfter("LifecycleResumeEffect(updater) {").substringBefore("onPauseOrDispose"))
        assertTrue("rememberSaveable(saver = UpdateDialogRequests.Saver)" in host)
    }

    @Test fun permissionIsReadAgainOnResume() {
        val resume = host.substringAfter("LifecycleResumeEffect(updater) {").substringBefore("onPauseOrDispose")
        assertTrue("canInstall.value = canInstallUpdates(context)" in resume)
        assertTrue("installPermissionIntent(context)" in host)
    }

    @Test fun neverSendsPeopleToGitHubExceptTheReleasePageFallback() {
        assertFalse("apkUrl" in dialog)
        // The only link the host opens is the release page; the APK is downloaded by the updater, never by the browser.
        assertEquals(listOf("r.pageUrl"), Regex("""openUri\(([^)]*)\)""").findAll(host).map { it.groupValues[1] }.toList())
        assertTrue("isTrustedReleaseUrl(r.pageUrl)" in host)
    }

    @Test fun onlyTheGoldActionUsesThePrimaryStyle() {
        // PixelButton defaults to Primary (gold): every other button in the dialog must say Secondary.
        val calls = Regex("""PixelButton\(([^\n]*)""").findAll(dialog).map { it.groupValues[1] }.toList()
        assertTrue(calls.size >= 10)
        for (c in calls) assertTrue(c, c.startsWith("gold!!") || "PixelButtonStyle.Secondary" in c)
        assertFalse("PixelButtonStyle.Primary" in dialog)
    }

    @Test fun closingClearsAStaleAllowAndEveryActionMustBeWired() {
        val close = host.substringAfter("fun close(later: Boolean) {").substringBefore("\n    }\n")
        assertTrue("awaitingAllow = false" in close)
        val actions = dialog.substringAfter("class UpdateDialogActions(").substringBefore("\n)\n")
        assertFalse("= {}" in actions)
    }

    @Test fun movingNumbersDoNotJitterAndOnlyTheProgressReadsThem() {
        val progress = dialog.substringAfter("private fun DownloadProgress(").substringBefore("\n}\n")
        assertFalse("OneLineText" in progress)
        assertTrue("numberHero" in progress && "\"tnum\"" in progress)
        // The host never reads the progress itself; only the dialog's progress part does.
        assertFalse("val run by" in host)
    }

    /** H7b: hidden, the download shows as a notification until the pop-up opens again. */
    @Test fun aHiddenDownloadShowsAsANotification() {
        assertTrue("notice.follow(r)" in host.substringAfter("onHide = {").substringBefore("},"))
        assertTrue("LaunchedEffect(notice) { notice.stop() }" in host)
    }

    @Test fun theShownReleaseSurvivesRotation() {
        val r = AppRelease("0.18.0", 1800, "Notes", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.18.0", "https://x/a.apk", 18_500_000, "ab")
        val saver = UpdateDialogRequests.Saver
        val saved = with(saver) { SaverScope { true }.save(UpdateDialogRequests(true, false, true, r)) }!!
        val back = saver.restore(saved)!!
        assertEquals(r, back.release)
        assertTrue(back.open && back.shownThisLaunch && !back.checkAsked)
        val empty = saver.restore(with(saver) { SaverScope { true }.save(UpdateDialogRequests()) }!!)!!
        assertEquals(null, empty.release)
    }
}
