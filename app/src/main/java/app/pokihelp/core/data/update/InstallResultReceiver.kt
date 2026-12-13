package app.pokihelp.core.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import app.pokihelp.PokiHelpApp

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updates = (context.applicationContext as PokiHelpApp).container.updates
        try {
            when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirm = if (Build.VERSION.SDK_INT >= 34) {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    }
                    if (confirm == null) {
                        updates.installFailed("Install couldn't start — tap Retry")
                        return
                    }
                    val appContext = context.applicationContext
                    updates.awaitConfirmation { appContext.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    // A background startActivity is silently blocked, so only launch in the foreground;
                    // otherwise MainActivity.onResume (or the "Finish installing" button) confirms later.
                    if ((appContext as PokiHelpApp).isInForeground) updates.confirmInstall()
                }
                PackageInstaller.STATUS_SUCCESS -> Unit // the process is replaced by the new version
                PackageInstaller.STATUS_FAILURE_ABORTED -> updates.installFailed("Install cancelled")
                else -> {
                    val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    updates.installFailed(if (detail.isNullOrBlank()) "Install failed" else "Install failed ($detail)")
                }
            }
        } catch (e: Exception) {
            updates.installFailed("Install failed")
        }
    }
}
