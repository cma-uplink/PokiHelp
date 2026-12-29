package app.pokihelp.core.data.update

import android.content.Context
import app.pokihelp.AppIdentity
import app.pokihelp.core.notify.Notifier
import app.pokihelp.ui.LaunchTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch

/** What the notification of a hidden download shows. [percent] null: the size is not known. [running] false: it ended, a tap says how. */
data class DownloadNote(val title: String, val text: String, val percent: Int?, val running: Boolean)

/** The notification for [run] of [version] while its pop-up is hidden; null when there is nothing to say (cancelled, installing). */
fun downloadNote(run: UpdateRun, version: String): DownloadNote? = when (run) {
    is UpdateRun.Downloading -> DownloadNote("Downloading $version", progressLine(run.bytes, run.total), progressPercent(run.bytes, run.total), running = true)
    is UpdateRun.Ready -> DownloadNote("${AppIdentity.APP_NAME} $version is ready", "Your teams stay.", null, running = false)
    is UpdateRun.Failed -> DownloadNote("Update did not finish", run.reason.message, null, running = false)
    UpdateRun.Idle, UpdateRun.Installing, UpdateRun.Installed -> null
}

/**
 * The download's progress as an Android notification, from "Hide" until the pop-up opens again. It moves once per percent (once
 * per megabyte when the size is not known) and makes no sound. Its last word (ready, or why it stopped) stays until it is tapped.
 */
class DownloadNotice(private val state: StateFlow<UpdateRun>, private val scope: CoroutineScope, private val show: (DownloadNote?, versionCode: Int) -> Unit) {
    private var job: Job? = null

    constructor(context: Context, updater: ApkUpdater, scope: CoroutineScope) : this(
        updater.state, scope, { note, code -> Notifier.postDownload(context, note, Notifier.tapIntent(context, LaunchTarget.UpdateDialog(code))) },
    )

    @Synchronized fun follow(release: AppRelease) {
        job?.cancel()
        job = scope.launch {
            state.distinctUntilChanged { a, b -> a is UpdateRun.Downloading && b is UpdateRun.Downloading && step(a) == step(b) }
                .map { downloadNote(it, release.versionName) }
                .transformWhile { emit(it); it?.running == true }
                .collect { show(it, release.versionCode) }
        }
    }

    /** Always takes the notification away: an earlier run of the app may have left it. */
    @Synchronized fun stop() {
        job?.cancel()
        job = null
        show(null, 0)
    }

    private fun step(run: UpdateRun.Downloading): String = progressPercent(run.bytes, run.total)?.let { "$it%" } ?: "${run.bytes / 1_000_000} MB"
}
