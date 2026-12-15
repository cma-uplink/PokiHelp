package app.pokihelp.feature.ranked

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.pokihelp.R
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.matchesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

const val SEASON_CHANNEL = "season_goals"
private const val ACTION_REMIND = "app.pokihelp.action.SEASON_REMINDER"
private const val NOTIFICATION_ID = 7001

/** Weekly season reminders (spec 8.9): one inexact alarm for Sundays 18:00 local, set while any season wants it. */
object SeasonReminders {
    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, SeasonReminderReceiver::class.java).setAction(ACTION_REMIND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Sets or clears the alarm to match [seasons]. Inexact, so no exact-alarm permission is needed and it may come late. */
    fun sync(context: Context, seasons: List<Season>) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        if (needsAlarm(seasons, LocalDate.now())) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextReminderAt(System.currentTimeMillis(), ZoneId.systemDefault()), pending(context))
        } else am.cancel(pending(context))
    }

    /** Android 13+ needs the runtime permission; every version can have notifications switched off in Settings. */
    fun needsPermission(context: Context) = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun canNotify(context: Context) = !needsPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    internal fun post(context: Context, text: String) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(SEASON_CHANNEL, "Season goals", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A weekly reminder of your season goals."
        })
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        val n = NotificationCompat.Builder(context, SEASON_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Season goals")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { nm.notify(NOTIFICATION_ID, n) } catch (e: SecurityException) { } // permission withdrawn between the check and here
    }
}

/** Fires the weekly reminder and sets the next one; after a reboot or an app update it only sets the alarm again. */
class SeasonReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val state = SeasonStore(app.seasonsDataStore).state.first()
                if (state.error) return@launch
                val today = LocalDate.now()
                if (intent.action == ACTION_REMIND) reminderSeason(state.seasons, today)?.let { s ->
                    val matches = MatchLogStore(app.matchesDataStore).state.first().matches
                    SeasonReminders.post(app, reminderText(s, seasonMatches(s, matches, ZoneId.systemDefault()), today))
                }
                SeasonReminders.sync(app, state.seasons)
            } finally {
                done.finish()
            }
        }
    }
}
