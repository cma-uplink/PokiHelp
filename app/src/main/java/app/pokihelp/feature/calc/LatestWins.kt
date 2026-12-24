package app.pokihelp.feature.calc

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Works out a screen's state on [work] (Dispatchers.Default in the app) so a slider drag never waits on it, latest input wins:
 * a newer [run] cancels the one still working, and a cancelled result is never applied (withContext drops it on the way back).
 * Call from the main thread only. With an inline [work] (tests pass Dispatchers.Unconfined) it all happens at once, in the call.
 */
internal class LatestWins<T>(private val scope: CoroutineScope, private val work: CoroutineDispatcher) {
    private var job: Job? = null

    fun run(compute: () -> T, apply: (T) -> Unit) {
        job?.cancel()
        // Undispatched: the hop to [work] starts now, not after the next main-thread frame.
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) { apply(withContext(work) { compute() }) }
    }
}
