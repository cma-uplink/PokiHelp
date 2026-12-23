package app.pokihelp.core.data.update

import app.pokihelp.AppIdentity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.pokihelp.BuildConfig
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.core.notify.Notifier

/** The text of the after-update notice. */
fun updatedText(versionName: String) = "${AppIdentity.APP_NAME} updated to $versionName. Tap to open"

/**
 * Posts through [Notifier] on the app-update channel. Not exported: `MY_PACKAGE_REPLACED` is a system broadcast sent only to the replaced app, which non-exported receivers
 * get. Posts the after-update notice. Debug builds post only when the update test base is set, so every install from
 * Android Studio doesn't post one.
 */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (BuildConfig.DEBUG && updateTestBase == null) return
        val app = context.applicationContext
        // Tap: opens the app (the update is done, so there is no dialog to show).
        Notifier.post(app, NotifyKind.UPDATE, AppIdentity.APP_NAME, updatedText(BuildConfig.VERSION_NAME), Notifier.tapIntent(app, null))
    }
}
