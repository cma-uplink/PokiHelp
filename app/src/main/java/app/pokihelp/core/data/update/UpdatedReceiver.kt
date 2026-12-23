package app.pokihelp.core.data.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.pokihelp.BuildConfig
import app.pokihelp.R
import app.pokihelp.feature.ranked.SeasonReminders

/** The text of the after-update notice. */
fun updatedText(versionName: String) = "Wardeko updated to $versionName. Tap to open"

/**
 * Small local helper for the after-update notice, on the UPDATE channel. Task 4 moves it onto `Notifier`.
 * Posts nothing when notifications are off or not allowed.
 */
object UpdateNotice {
    const val CHANNEL = "app_update"
    private const val NOTIFICATION_ID = 7101

    fun postUpdated(context: Context, versionName: String) {
        if (!SeasonReminders.canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_LOW).apply {
            description = "When a new Wardeko is out or has been installed."
        })
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.let { PendingIntent.getActivity(context, NOTIFICATION_ID, it, PendingIntent.FLAG_IMMUTABLE) }
        val text = updatedText(versionName)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_season)
            .setContentTitle("Wardeko")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { nm.notify(NOTIFICATION_ID, n) } catch (e: SecurityException) { } // permission withdrawn between the check and here
    }
}

/**
 * Not exported: `MY_PACKAGE_REPLACED` is a system broadcast sent only to the replaced app, which non-exported receivers
 * get. Posts the after-update notice. Debug builds post only when the update test base is set, so every install from
 * Android Studio doesn't post one.
 */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (BuildConfig.DEBUG && updateTestBase == null) return
        UpdateNotice.postUpdated(context.applicationContext, BuildConfig.VERSION_NAME)
    }
}
