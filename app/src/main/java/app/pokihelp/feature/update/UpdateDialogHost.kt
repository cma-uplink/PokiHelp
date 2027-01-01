package app.pokihelp.feature.update

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.BuildConfig
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.update.ApkUpdater
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.DownloadNotice
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.data.update.UpdateRun
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.data.update.canInstallUpdates
import app.pokihelp.core.data.update.installPermissionIntent
import app.pokihelp.core.data.update.isTrustedReleaseUrl
import app.pokihelp.core.data.update.mayGetReady
import app.pokihelp.core.data.update.shouldShowUpdateDialog
import app.pokihelp.core.notify.Notifier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long the pop-up waits for a finished file to be checked before it shows the download. */
private const val READY_FILE_MS = 600L

/**
 * Who asked for the update dialog, and the release it shows. Kept across rotation; [shownThisLaunch] makes the automatic
 * dialog appear at most once per launch, and a dialog opened by hand (Home card, Settings) counts as that one.
 */
@Stable
class UpdateDialogRequests(
    open: Boolean = false, checkAsked: Boolean = false, shownThisLaunch: Boolean = false, release: AppRelease? = null,
) {
    var open by mutableStateOf(open)
    /** Settings' "Check app" is running: an Available answer opens the dialog. */
    var checkAsked by mutableStateOf(checkAsked)
    var shownThisLaunch by mutableStateOf(shownThisLaunch)
    /** The release last offered. Saved, so the dialog stays after rotation even when the check's answer is gone (card dismissed). */
    var release by mutableStateOf(release)

    /** Opens the dialog (the Home card's and Settings' "Update now"). */
    fun show() {
        shownThisLaunch = true
        open = true
    }

    companion object {
        val Saver = listSaver<UpdateDialogRequests, Any?>(
            save = {
                val r = it.release
                listOf(it.open, it.checkAsked, it.shownThisLaunch, r?.versionName, r?.versionCode, r?.notes, r?.pageUrl, r?.apkUrl, r?.apkSize, r?.sha256)
            },
            restore = { v ->
                val release = (v[3] as String?)?.let { name ->
                    AppRelease(name, v[4] as Int, v[5] as String, v[6] as String, v[7] as String?, v[8] as Long, v[9] as String?)
                }
                UpdateDialogRequests(v[0] as Boolean, v[1] as Boolean, v[2] as Boolean, release)
            },
        )
    }
}

/** Wi-Fi or another network that does not count the data. */
private fun onFreeNetwork(context: Context): Boolean = context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == false

@Composable
fun rememberUpdateDialogRequests(): UpdateDialogRequests = rememberSaveable(saver = UpdateDialogRequests.Saver) { UpdateDialogRequests() }

/**
 * Hosts the update dialog above the app. The caller composes it only after first run; [dataReady] is true once the game data
 * has loaded, and only then may the dialog open on its own (when [shouldShowUpdateDialog] says so, once per launch).
 * Closing counts as Later (3 days), except while it downloads or installs: then it only hides the dialog and the work carries on.
 * The download's progress is never read here: the dialog's progress part reads it, so a tick redraws only that part.
 */
@Composable
fun UpdateDialogHost(
    controller: UpdateController,
    updater: ApkUpdater,
    notice: DownloadNotice,
    prefs: Preferences,
    requests: UpdateDialogRequests,
    dataReady: Boolean,
) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val update by controller.state.collectAsStateWithLifecycle()
    val run = updater.state.collectAsStateWithLifecycle() // a State, read lazily below
    val answers by prefs.updatePrompt.collectAsStateWithLifecycle(null)
    val canInstall = remember { mutableStateOf(canInstallUpdates(context)) }
    // "Allow updates" was tapped: back from Android's screen with the permission given, the install carries on by itself.
    var awaitingAllow by rememberSaveable { mutableStateOf(false) }
    val available = (update as? UpdateState.Available)?.release
    val readyRelease by remember { derivedStateOf { (run.value as? UpdateRun.Ready)?.release } }
    val latest = available ?: readyRelease
    // "Update now" asks for notifications once (Android 13+), so the after-update notice can show; the download starts whatever the answer.
    var startAfterAsk by rememberSaveable { mutableStateOf(false) } // survives rotation while Android's prompt shows
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (startAfterAsk) (requests.release ?: latest)?.let(updater::start)
        startAfterAsk = false
    }
    fun updateNow(release: AppRelease) {
        scope.launch {
            if (Notifier.needsPermission(context) && !prefs.notifyAsked()) {
                prefs.setNotifyAsked()
                startAfterAsk = true
                try { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) } catch (e: Exception) { startAfterAsk = false; updater.start(release) }
            } else {
                updater.start(release)
            }
        }
    }
    LaunchedEffect(latest) {
        if (latest == null) return@LaunchedEffect
        // Found while the app stayed open: a version newer than the one already offered gets its own pop-up.
        if (latest.versionCode > (requests.release?.versionCode ?: latest.versionCode)) requests.shownThisLaunch = false
        requests.release = latest
    }
    val state = remember(run, canInstall) { { updateDialogState(run.value, canInstall.value) } }

    LifecycleResumeEffect(updater) {
        canInstall.value = canInstallUpdates(context)
        if (awaitingAllow && canInstall.value && updater.state.value is UpdateRun.Ready) {
            awaitingAllow = false
            updater.install()
        }
        // Nothing open or on its way: look for a version that came out while the app was in the background.
        if (!requests.open && updater.state.value == UpdateRun.Idle) controller.recheck()
        onPauseOrDispose { }
    }
    LaunchedEffect(dataReady, available, answers) {
        val a = answers ?: return@LaunchedEffect // not loaded yet: a skipped version must never flash up
        if (!dataReady || requests.shownThisLaunch) return@LaunchedEffect
        // On Wi-Fi the update downloads by itself and the pop-up shows how far it is (owner 2027-01-01: waiting for the whole file looked like
        // nothing happened). The short wait is for a file an earlier launch finished. On mobile data the pop-up asks first.
        available?.takeIf { mayGetReady(it, BuildConfig.VERSION_CODE, a.skippedCode) }?.let { r ->
            val free = onFreeNetwork(context)
            updater.startQuietly(r, fetch = free)
            withTimeoutOrNull(if (free) READY_FILE_MS else Long.MAX_VALUE) { updater.state.first { it !is UpdateRun.Downloading } }
            if (requests.shownThisLaunch) return@LaunchedEffect // opened by hand meanwhile
        }
        if (shouldShowUpdateDialog(System.currentTimeMillis(), a.lastPrompt, a.skippedCode, available, BuildConfig.VERSION_CODE, a.laterCode)) requests.show()
    }
    LaunchedEffect(update) {
        if (!requests.checkAsked) return@LaunchedEffect
        when (update) {
            is UpdateState.Available -> { requests.checkAsked = false; requests.show() }
            UpdateState.UpToDate, is UpdateState.Failed -> requests.checkAsked = false
            UpdateState.Idle, UpdateState.Checking -> Unit
        }
    }

    val r = requests.release ?: latest ?: return
    if (!requests.open) return
    LaunchedEffect(notice) { notice.stop() } // the pop-up shows the progress itself
    LaunchedEffect(updater) { updater.watched() }
    // The last fallback, and only ever this repo's own release page.
    fun openPage() {
        if (!isTrustedReleaseUrl(r.pageUrl)) return
        try { uri.openUri(r.pageUrl) } catch (ignored: Exception) { } // no browser: the dialog stays as it is
    }
    fun close(later: Boolean) {
        requests.open = false
        awaitingAllow = false // closed without coming back allowed: a later resume must not install by surprise
        if (later) scope.launch { prefs.setUpdateLater(System.currentTimeMillis(), r.versionCode) }
    }
    UpdateDialog(
        r, state,
        UpdateDialogActions(
            onUpdateNow = { updateNow(r) },
            onCancel = updater::cancel,
            onInstall = { if (!updater.install()) canInstall.value = canInstallUpdates(context) },
            onAllow = {
                awaitingAllow = true
                if (runCatching { context.startActivity(installPermissionIntent(context)) }.isFailure) awaitingAllow = false
            },
            onRetry = { updater.start(r) },
            onOpenPage = ::openPage,
            onLater = { close(later = true) },
            onSkip = {
                updater.cancel()
                controller.dismiss()
                scope.launch { prefs.setUpdateSkipped(r.versionCode) }
                close(later = false)
            },
            onHide = {
                if (updater.state.value is UpdateRun.Downloading) notice.follow(r)
                close(later = false)
            },
        ),
    )
}
