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
import app.pokihelp.core.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

const val SEASON_CHANNEL = "season_goals"
private const val NOTIFICATION_ID = 7001

/** The system broadcasts the exported [SeasonBootReceiver] answers; anything else is ignored. */
val REARM_ACTIONS = setOf(
    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
)

/** What one alarm does: post about [post] (null: nothing), then set the next alarm when [arm]. */
data class ReminderPlan(val post: Season?, val arm: Boolean)

/**
 * A failed read posts nothing but still sets the next alarm, so one bad read never ends the weekly chain (a later good read
 * cancels it if every reminder is off). [state] null = the read threw.
 */
fun reminderPlan(state: SeasonsState?, today: LocalDate): ReminderPlan =
    if (state == null || state.error) ReminderPlan(null, arm = true)
    else ReminderPlan(reminderSeason(state.seasons, today), needsAlarm(state.seasons, today))

/** Weekly season reminders (spec 8.9): one inexact alarm for Sundays 18:00 local, set while any season wants it. */
object SeasonReminders {
    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, SeasonAlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Inexact, so no exact-alarm permission is needed and it may come a little late. */
    fun setArmed(context: Context, arm: Boolean) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        if (arm) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextReminderAt(System.currentTimeMillis(), ZoneId.systemDefault()), pending(context))
        else am.cancel(pending(context))
    }

    /** Reads the seasons and sets or clears the alarm to match. Used at app start, after saves and by both receivers. */
    suspend fun syncStored(context: Context) {
        val app = context.applicationContext
        setArmed(app, reminderPlan(readSeasons(app), LocalDate.now()).arm)
    }

    internal suspend fun readSeasons(app: Context): SeasonsState? =
        try { SeasonStore(app.seasonsDataStore).state.first() } catch (e: Exception) { null }

    /** One rule for every alert: see [Notifier]. */
    fun needsPermission(context: Context) = Notifier.needsPermission(context)

    fun canNotify(context: Context) = Notifier.canNotify(context)

    /** [line]: the goal in short; [text]: the days left and what is still to do, when the notification is opened. */
    internal fun post(context: Context, line: String, text: String) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        // A weekly nudge: low importance, no sound or buzz.
        nm.createNotificationChannel(NotificationChannel(SEASON_CHANNEL, "Season goals", NotificationManager.IMPORTANCE_LOW).apply {
            description = "A weekly reminder of your season goals."
            setSound(null, null)
            enableVibration(false)
        })
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        val n = NotificationCompat.Builder(context, SEASON_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_season)
            .setContentTitle("Season goals")
            .setContentText(line)
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (line == text) text else "$line\n$text"))
            .setSilent(true)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { nm.notify(NOTIFICATION_ID, n) } catch (e: SecurityException) { } // permission withdrawn between the check and here
    }
}

/** Not exported: only our own alarm (an explicit PendingIntent) reaches it. Posts the reminder and sets the next one. */
class SeasonAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val today = LocalDate.now()
                val plan = reminderPlan(SeasonReminders.readSeasons(app), today)
                plan.post?.let { s ->
                    // An unreadable match log posts nothing: "30 wins to go" from zero matches would be wrong.
                    val log = runCatching { MatchLogStore(app.matchesDataStore).state.first() }.getOrNull()?.takeIf { !it.error }
                    if (log != null) {
                        val played = seasonMatches(s, log.matches, ZoneId.systemDefault())
                        val text = reminderText(s, played, today)
                        SeasonReminders.post(app, reminderGoal(s, played) ?: text, text)
                    }
                }
                SeasonReminders.setArmed(app, plan.arm)
            } finally {
                done.finish()
            }
        }
    }
}

/** Exported for the system's boot, app-update and clock broadcasts only; it never posts, it only sets the alarm again. */
class SeasonBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in REARM_ACTIONS) return
        val app = context.applicationContext
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { SeasonReminders.syncStored(app) } finally { done.finish() }
        }
    }
}
