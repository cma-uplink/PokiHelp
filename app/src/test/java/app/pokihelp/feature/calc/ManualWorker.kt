package app.pokihelp.feature.calc

import kotlinx.coroutines.CoroutineDispatcher
import kotlin.coroutines.CoroutineContext

/** A worker thread run by hand, so a build can be held in flight (or finished but not yet handed back) while the test acts. */
class ManualWorker : CoroutineDispatcher() {
    val queue = ArrayDeque<Runnable>()
    override fun dispatch(context: CoroutineContext, block: Runnable) { queue.addLast(block) }
    fun drain() { while (queue.isNotEmpty()) queue.removeFirst().run() }
}
