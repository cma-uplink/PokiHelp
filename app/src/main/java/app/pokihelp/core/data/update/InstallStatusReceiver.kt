package app.pokihelp.core.data.update

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import app.pokihelp.PokiHelpApp

/** What the receiver does with one PackageInstaller status. */
sealed interface InstallStep {
    /** Android wants the person to confirm (first update, before Wardeko is the installer of record): open its screen. */
    data object Confirm : InstallStep
    data class Done(val outcome: InstallOutcome) : InstallStep
}

/** PENDING_USER_ACTION opens the confirm screen and leaves the updater Installing; every other status ends the install. */
fun installStep(status: Int, message: String?): InstallStep =
    if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) InstallStep.Confirm else InstallStep.Done(installOutcome(status, message))

/** What a final PackageInstaller status means for the update. */
fun installOutcome(status: Int, message: String?): InstallOutcome = when (status) {
    PackageInstaller.STATUS_SUCCESS -> InstallOutcome.Success
    PackageInstaller.STATUS_FAILURE_ABORTED -> InstallOutcome.Aborted
    PackageInstaller.STATUS_FAILURE_STORAGE -> InstallOutcome.Failure(UpdateFailure.Storage)
    else -> InstallOutcome.Failure(UpdateFailure.InstallFailed(message))
}

/**
 * Not exported: only the PackageInstaller status PendingIntent (explicit, made by [AndroidApkPlatform.commit]) reaches it.
 * Opens Android's confirm screen when the installer asks for it (telling the updater whether it opened), and hands every
 * other answer to the updater.
 */
class InstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val session = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, ApkUpdater.NO_SESSION)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val step = installStep(status, message)
        if (step == InstallStep.Confirm) {
            val confirm = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            val opened = try {
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } != null
            } catch (e: ActivityNotFoundException) {
                Log.w("Update", "No confirm screen for the install", e)
                false
            } catch (e: SecurityException) {
                Log.w("Update", "The confirm screen could not open", e)
                false
            }
            (context.applicationContext as? PokiHelpApp)?.container?.apkUpdater?.onConfirm(session, opened)
            return
        }
        if (status != PackageInstaller.STATUS_SUCCESS) Log.w("Update", "Install ended with status $status: $message")
        val app = context.applicationContext as? PokiHelpApp ?: return
        app.container.apkUpdater.onInstallResult(session, (step as InstallStep.Done).outcome)
    }
}
