package app.pokihelp.feature.calc

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Works out a screen's state on [work] (Dispatchers.Default in the app) so a slider drag never waits on it, latest input wins:
 * a newer [run] cancels the one still working, and a cancelled result is never applied (withContext drops it on the way back).
 * Call from the main thread only. With an inline [work] (tests pass Dispatchers.Unconfined) it all happens at once, in the call.
 */
internal class LatestWins<T>(private val scope: CoroutineScope, work: CoroutineDispatcher) {
    private var job: Job? = null

    // One build at a time: a build can't stop part way, so an overtaken one runs to its end, but the ones queued behind it are
    // dropped before they start. A fast slider drag then never keeps every core busy with stale builds. Unconfined (tests) has
    // no lanes and runs in the call anyway.
    private val lane = if (work === Dispatchers.Unconfined) work else work.limitedParallelism(1)

    fun run(compute: () -> T, apply: (T) -> Unit) {
        job?.cancel()
        // Undispatched: the hop to [lane] starts now, not after the next main-thread frame.
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) { apply(withContext(lane) { compute() }) }
    }
}
