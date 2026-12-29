package app.pokihelp.feature.update

import app.pokihelp.AppIdentity
import app.pokihelp.core.data.update.UpdateFailure
import app.pokihelp.core.data.update.UpdateRun
import app.pokihelp.core.data.update.progressLine
import app.pokihelp.core.data.update.progressPercent

/** What the update dialog shows for one [UpdateRun]: see [updateDialogState]. */
sealed interface UpdateDialogState {
    /** Nothing downloaded yet: gold "Update now", plus Later and Skip this version. */
    data object Offer : UpdateDialogState

    /** [percent] is null while the size is unknown; [percentText] is "67%" (or "Downloading…"), [line] is the progress line. */
    data class Downloading(val percent: Int?, val percentText: String, val line: String) : UpdateDialogState

    /** Downloaded and verified, but Android doesn't yet let Wardeko install: the one-line explainer and "Allow updates". */
    data object NeedsPermission : UpdateDialogState

    /** Downloaded, verified and allowed: gold "Restart & update". */
    data object Ready : UpdateDialogState

    /** The installer has it: Wardeko closes and reopens on its own. */
    data object Installing : UpdateDialogState

    /** [reason] is the line to show; [canRetry] is false when only the release page can help. */
    data class Failed(val reason: String, val canRetry: Boolean) : UpdateDialogState
}

/**
 * Maps the updater's run to what the dialog shows. [canInstall] is Android's "Install unknown apps" answer for Wardeko,
 * read again whenever the app resumes (the person may have just come back from the Allow screen).
 */
fun updateDialogState(run: UpdateRun, canInstall: Boolean): UpdateDialogState = when (run) {
    UpdateRun.Idle -> UpdateDialogState.Offer
    is UpdateRun.Downloading -> {
        val percent = progressPercent(run.bytes, run.total)
        UpdateDialogState.Downloading(percent, percent?.let { "$it%" } ?: "Downloading…", progressLine(run.bytes, run.total, run.bytesPerSec))
    }
    is UpdateRun.Ready -> if (canInstall) UpdateDialogState.Ready else UpdateDialogState.NeedsPermission
    UpdateRun.Installing, UpdateRun.Installed -> UpdateDialogState.Installing
    is UpdateRun.Failed -> UpdateDialogState.Failed(
        run.reason.message,
        canRetry = run.reason != UpdateFailure.NoDownload && run.reason != UpdateFailure.NoChecksum,
    )
}

/**
 * [state] with a running download hidden (null). The dialog keys its layout on this, so the five progress ticks a second
 * redraw only the progress part, which reads the live state itself.
 */
fun settledState(state: UpdateDialogState): UpdateDialogState? = state.takeUnless { it is UpdateDialogState.Downloading }

/** The one gold button of [state], or null when the state has none (a download or install is running). */
fun goldAction(state: UpdateDialogState): String? = when (state) {
    UpdateDialogState.Offer -> "Update now"
    is UpdateDialogState.Downloading -> null
    UpdateDialogState.NeedsPermission -> "Allow updates"
    UpdateDialogState.Ready -> "Restart & update"
    UpdateDialogState.Installing -> null
    is UpdateDialogState.Failed -> if (state.canRetry) "Try again" else RELEASE_PAGE
}

/** The pop-up's title for [version] in [settled], null while it downloads. */
fun updateTitle(version: String, settled: UpdateDialogState?): String = when (settled) {
    null, is UpdateDialogState.Downloading -> "Downloading $version"
    UpdateDialogState.Offer -> "${AppIdentity.APP_NAME} $version is available"
    UpdateDialogState.NeedsPermission -> "Android needs your permission"
    UpdateDialogState.Ready -> "${AppIdentity.APP_NAME} $version is ready"
    UpdateDialogState.Installing -> "Installing $version"
    is UpdateDialogState.Failed -> "Update did not finish"
}

/**
 * Whether closing the dialog in [state] counts as "Later" (no automatic dialog for 3 days). Once a download has started,
 * closing only hides the dialog: the download carries on and the Home card opens it again.
 */
fun closeRecordsLater(state: UpdateDialogState): Boolean = state == UpdateDialogState.Offer || state is UpdateDialogState.Failed

internal const val RELEASE_PAGE = "Release page"

/** The explainer above "Allow updates" (spec 2). */
internal const val ALLOW_UPDATES_LINE = "Turn on for ${AppIdentity.APP_NAME}"

internal const val INSTALLING_LINE = "Installing… ${AppIdentity.APP_NAME} will close and reopen"
