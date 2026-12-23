package app.pokihelp.core.data.update

import app.pokihelp.AppIdentity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.pokihelp.BuildConfig
import app.pokihelp.PokiHelpApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.core.notify.Notifier

/** The title of the after-update notice. */
fun updatedTitle(versionName: String) = "Updated to $versionName"

/** The text of the after-update notice. */
fun updatedText() = "Tap to open ${AppIdentity.APP_NAME}."

/** The notice is for a real update only: the versionCode went up. A downgrade, a reinstall of the same build or a first record posts nothing wrongly. */
fun shouldPostUpdated(lastSeen: Int?, current: Int): Boolean = lastSeen == null || current > lastSeen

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
        val before = (app as? PokiHelpApp)?.versionBefore ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // The app start already stored this build's code; [before] is what the previous run stored.
                val post = shouldPostUpdated(before.await(), BuildConfig.VERSION_CODE)
                // Tap: opens the app (the update is done, so there is no dialog to show).
                if (post) Notifier.post(app, NotifyKind.UPDATE, updatedTitle(BuildConfig.VERSION_NAME), updatedText(), Notifier.tapIntent(app, null))
            } finally {
                pending.finish()
            }
        }
    }
}
