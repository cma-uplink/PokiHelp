package app.pokihelp.core.notify

import android.app.job.JobParameters
import android.app.job.JobService
import android.util.Log
import app.pokihelp.PokiHelpApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Not exported; only the system's job scheduler may bind it. Runs [NotifyRun] and never crashes the app. */
class NotifyJobService : JobService() {
    private var work: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onStartJob(params: JobParameters): Boolean {
        val container = (application as PokiHelpApp).container
        work = scope.launch {
            try {
                NotifyRun(AndroidNotifyEnv(applicationContext, container)).runAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.w("Notify", "Alert check stopped until the next run", e)
            } finally {
                // A stopped job was already handed back to the system by onStopJob.
                if (currentCoroutineContext().isActive) jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true // try again at the next window
    }

    override fun onDestroy() {
        scope.coroutineContext[Job]?.cancel()
        super.onDestroy()
    }
}
