package app.pokihelp.core.crash

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The newest crash log of [store], one state for the whole app: after [clear] no screen shows it or can send it any more. */
class LastCrashLog(private val store: CrashLogStore, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val lock = Mutex()
    private val state = MutableStateFlow<CrashLog?>(null)
    val log: StateFlow<CrashLog?> = state.asStateFlow()

    /** Reads the newest log again; the lock keeps a read that started before [clear] from bringing the log back. */
    suspend fun refresh() = lock.withLock { state.value = withContext(io) { store.latest() } }

    /** Gone from the screens at once, then from the phone. */
    suspend fun clear() {
        state.value = null
        lock.withLock { withContext(io) { store.clear() }; state.value = null }
    }
}
