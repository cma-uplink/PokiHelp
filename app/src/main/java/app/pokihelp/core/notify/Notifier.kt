package app.pokihelp.core.notify

import app.pokihelp.AppIdentity
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.pokihelp.MainActivity
import app.pokihelp.R
import app.pokihelp.core.data.update.DownloadNote
import app.pokihelp.ui.LaunchTarget

/** The five kinds of alert, each with a channel of its own so the person can switch one off in system settings. */
enum class NotifyKind(val channelId: String, val title: String, val notificationId: Int) {
    UPDATE("app_update", "App updates", 7101),
    REGULATION("regulation", "New regulation", 7102),
    WATCHLIST("watchlist", "Watchlist", 7103),
    TEAMS("team_alerts", "Team alerts", 7104),
    CODES("gift_codes", "New codes", 7107),
}

/** The running download has an id of its own: the "is available" alert is not replaced by it. */
internal const val DOWNLOAD_ID = 7110
/** The offline pictures' download, beside an app update that may run at the same time. */
internal const val PICTURES_ID = 7111

/** One notification id per saved team, so two teams' alerts never replace each other. */
fun teamNotificationId(teamId: String): Int = 710_400 + (teamId.hashCode() and 0xFFFF)

/** A request code per target (and team), so the extras of one pending intent never overwrite another's. */
fun requestCodeOf(target: LaunchTarget?): Int = when (target) {
    null -> 7100
    is LaunchTarget.UpdateDialog -> 7101
    LaunchTarget.Regulation -> 7102
    LaunchTarget.Meta -> 7103
    is LaunchTarget.Pokemon -> 7105
    LaunchTarget.DataStatus -> 7106
    LaunchTarget.Codes -> 7107
    is LaunchTarget.Team -> 710_400 + (target.teamId.hashCode() and 0xFFFF)
}

object Notifier {
    /** Android 13+ needs the runtime permission; every version can have notifications switched off in Settings. */
    fun needsPermission(context: Context) = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun canNotify(context: Context) = !needsPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Idempotent: called before every post. The update, regulation and code alerts are rare and wanted, the other two a quiet nudge. */
    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        for (k in NotifyKind.entries) {
            val loud = k == NotifyKind.UPDATE || k == NotifyKind.REGULATION || k == NotifyKind.CODES
            nm.createNotificationChannel(
                NotificationChannel(k.channelId, k.title, if (loud) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW).apply {
                    description = when (k) {
                        NotifyKind.UPDATE -> "When a new ${AppIdentity.APP_NAME} is out or has been installed."
                        NotifyKind.REGULATION -> "When a new regulation starts."
                        NotifyKind.WATCHLIST -> "Big rank moves of your favourites and team Pokémon, and a Monday summary."
                        NotifyKind.TEAMS -> "When a saved team gets a new top threat it has no answer to."
                        NotifyKind.CODES -> "When there is a new Mystery Gift code."
                    }
                },
            )
        }
    }

    /** Posts nothing when notifications are off or not allowed. Never throws. */
    /** [source]: where the facts come from and when (shown under the text), for alerts about data. */
    fun post(context: Context, kind: NotifyKind, title: String, text: String, tap: PendingIntent?, id: Int = kind.notificationId, source: String? = null) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val n = NotificationCompat.Builder(context, kind.channelId)
            .setSmallIcon(R.drawable.ic_stat_wardeko)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (source == null) text else "$text\n$source"))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        try { nm.notify(id, n) } catch (e: SecurityException) { } // permission withdrawn between the check and here
    }

    /** The hidden update download: silent, with its bar while it runs; null takes it away. */
    fun postDownload(context: Context, note: DownloadNote?, tap: PendingIntent, id: Int = DOWNLOAD_ID) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (note == null) { nm.cancel(id); return }
        if (!canNotify(context)) return
        ensureChannels(context)
        val b = NotificationCompat.Builder(context, NotifyKind.UPDATE.channelId)
            .setSmallIcon(R.drawable.ic_stat_wardeko)
            .setContentTitle(note.title)
            .setContentText(note.text)
            .setContentIntent(tap)
            .setSilent(true)
            .setOngoing(note.running)
            .setAutoCancel(!note.running)
        if (note.running) b.setProgress(100, note.percent ?: 0, note.percent == null)
        try { nm.notify(id, b.build()) } catch (e: SecurityException) { } // permission withdrawn between the check and here
    }

    /** At app start: a download that was running when the app was closed is over, so its notification goes. One that says how it ended stays. */
    fun dropDeadDownload(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { if (nm.activeNotifications.any { it.id == DOWNLOAD_ID && it.isOngoing }) nm.cancel(DOWNLOAD_ID) }
    }

    /** Opens OneO on [target]; null just opens the app. Explicit and immutable: nothing outside can change it. */
    fun tapIntent(context: Context, target: LaunchTarget?, requestCode: Int = requestCodeOf(target)): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (target != null) {
            intent.action = LaunchTarget.actionOf(target)
            if (target is LaunchTarget.UpdateDialog) target.versionCode?.let { intent.putExtra(LaunchTarget.EXTRA_VERSION, it) }
            if (target is LaunchTarget.Team) {
                intent.putExtra(LaunchTarget.EXTRA_TEAM, target.teamId)
                target.threatId?.let { intent.putExtra(LaunchTarget.EXTRA_THREAT, it) }
            }
        }
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** The app's notification settings (Android 8+), else its app info page. */
    fun openSettings(context: Context) {
        val notif = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        try { context.startActivity(notif) } catch (e: ActivityNotFoundException) {
            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
        }
    }
}
