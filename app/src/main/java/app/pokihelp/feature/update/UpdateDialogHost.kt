package app.pokihelp.feature.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.data.update.UpdateRun
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.data.update.canInstallUpdates
import app.pokihelp.core.data.update.installPermissionIntent
import app.pokihelp.core.data.update.isTrustedReleaseUrl
import app.pokihelp.core.data.update.shouldShowUpdateDialog
import kotlinx.coroutines.launch

/**
 * Who asked for the update dialog. Kept across rotation; [shownThisLaunch] makes the automatic dialog appear at most once per
 * launch, and a dialog opened by hand (Home card, Settings) counts as that one.
 */
@Stable
class UpdateDialogRequests(open: Boolean = false, checkAsked: Boolean = false, shownThisLaunch: Boolean = false) {
    var open by mutableStateOf(open)
    /** Settings' "Check app" is running: an Available answer opens the dialog. */
    var checkAsked by mutableStateOf(checkAsked)
    var shownThisLaunch by mutableStateOf(shownThisLaunch)

    /** Opens the dialog (the Home card's and Settings' "Update now"). */
    fun show() {
        shownThisLaunch = true
        open = true
    }

    companion object {
        val Saver = listSaver<UpdateDialogRequests, Boolean>(
            save = { listOf(it.open, it.checkAsked, it.shownThisLaunch) },
            restore = { UpdateDialogRequests(it[0], it[1], it[2]) },
        )
    }
}

@Composable
fun rememberUpdateDialogRequests(): UpdateDialogRequests = rememberSaveable(saver = UpdateDialogRequests.Saver) { UpdateDialogRequests() }

/**
 * Hosts the update dialog above the app. The caller composes it only after first run; [dataReady] is true once the game data
 * has loaded, and only then may the dialog open on its own (when [shouldShowUpdateDialog] says so, once per launch).
 * Closing before a download counts as Later (3 days); after, it only hides the dialog and the download carries on.
 */
@Composable
fun UpdateDialogHost(
    controller: UpdateController,
    updater: ApkUpdater,
    prefs: Preferences,
    requests: UpdateDialogRequests,
    dataReady: Boolean,
) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val update by controller.state.collectAsStateWithLifecycle()
    val run by updater.state.collectAsStateWithLifecycle()
    val answers by prefs.updatePrompt.collectAsStateWithLifecycle(null)
    var canInstall by remember { mutableStateOf(canInstallUpdates(context)) }
    // "Allow updates" was tapped: back from Android's screen with the permission given, the install carries on by itself.
    var awaitingAllow by rememberSaveable { mutableStateOf(false) }
    val available = (update as? UpdateState.Available)?.release
    // The release stays in the dialog while a new check runs or after the Home card was dismissed.
    var release by remember { mutableStateOf<AppRelease?>(null) }
    val latest = available ?: (run as? UpdateRun.Ready)?.release
    LaunchedEffect(latest) { if (latest != null) release = latest }

    LifecycleResumeEffect(updater) {
        canInstall = canInstallUpdates(context)
        if (awaitingAllow && canInstall && updater.state.value is UpdateRun.Ready) {
            awaitingAllow = false
            updater.install()
        }
        onPauseOrDispose { }
    }
    LaunchedEffect(dataReady, available, answers) {
        val a = answers ?: return@LaunchedEffect // not loaded yet: a skipped version must never flash up
        if (!dataReady || requests.shownThisLaunch) return@LaunchedEffect
        if (shouldShowUpdateDialog(System.currentTimeMillis(), a.lastPrompt, a.skippedCode, available, BuildConfig.VERSION_CODE)) requests.show()
    }
    LaunchedEffect(update) {
        if (!requests.checkAsked) return@LaunchedEffect
        when (update) {
            is UpdateState.Available -> { requests.checkAsked = false; requests.show() }
            UpdateState.UpToDate, is UpdateState.Failed -> requests.checkAsked = false
            UpdateState.Idle, UpdateState.Checking -> Unit
        }
    }

    val r = release ?: latest ?: return
    if (!requests.open) return
    val state = updateDialogState(run, canInstall)
    // The last fallback, and only ever this repo's own release page.
    fun openPage() {
        if (!isTrustedReleaseUrl(r.pageUrl)) return
        try { uri.openUri(r.pageUrl) } catch (ignored: Exception) { } // no browser: the dialog stays as it is
    }
    fun close(later: Boolean) {
        requests.open = false
        if (later) scope.launch { prefs.setUpdateLater(System.currentTimeMillis()) }
    }
    UpdateDialog(
        r, state,
        UpdateDialogActions(
            onUpdateNow = { updater.start(r) },
            onCancel = updater::cancel,
            onInstall = { if (!updater.install()) canInstall = canInstallUpdates(context) },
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
            onHide = { close(later = false) },
        ),
    )
}
