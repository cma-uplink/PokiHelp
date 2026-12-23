package app.pokihelp.core.notify

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context

/** What [NotifyJobs.sync] does for the switches and the job now pending. */
enum class SyncAction { SCHEDULE, KEEP, CANCEL }

/** Pure: nothing wanted cancels; the same job already pending stays (rescheduling would restart its clock); otherwise schedule. */
fun syncAction(wanted: Boolean, pendingMatches: Boolean): SyncAction = when {
    !wanted -> SyncAction.CANCEL
    pendingMatches -> SyncAction.KEEP
    else -> SyncAction.SCHEDULE
}

/** The one periodic job behind every alert (and the widget's refresh): about twice a day, best effort. */
object NotifyJobs {
    /** Negative: WorkManager (here through Glance) hands out ids from 0..Int.MAX_VALUE, so a negative id can never meet it. */
    const val JOB_ID = -7100
    const val PERIOD_MS = 12 * 60 * 60 * 1000L
    const val FLEX_MS = 4 * 60 * 60 * 1000L

    fun spec(context: Context): JobInfo =
        JobInfo.Builder(JOB_ID, ComponentName(context, NotifyJobService::class.java))
            .setPeriodic(PERIOD_MS, FLEX_MS)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setRequiresBatteryNotLow(true)
            .setPersisted(true)
            .build()

    /**
     * Scheduled while any alert is on or a widget is placed ([wanted]), cancelled otherwise. Called at app start, which also puts
     * the job back after an update (`MY_PACKAGE_REPLACED` cancels jobs), and whenever a switch changes. Never throws.
     */
    fun sync(context: Context, wanted: Boolean) {
        runCatching {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val pending = scheduler.getPendingJob(JOB_ID)
            val matches = pending != null && pending.isPeriodic && pending.intervalMillis == PERIOD_MS && pending.flexMillis == FLEX_MS
            when (syncAction(wanted, matches)) {
                SyncAction.CANCEL -> if (pending != null) scheduler.cancel(JOB_ID)
                SyncAction.KEEP -> Unit
                SyncAction.SCHEDULE -> scheduler.schedule(spec(context))
            }
        }
    }
}
