package app.pokihelp

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** A new, not yet existing temp file for a Preferences DataStore. */
fun tempPrefsFile(): File = File.createTempFile("prefs", ".preferences_pb").also { it.delete(); it.deleteOnExit() }

/** A real file-backed Preferences DataStore at [file]. */
fun tempPrefsStore(file: File = tempPrefsFile()): DataStore<Preferences> = PreferenceDataStoreFactory.create { file }

/** In-memory Preferences DataStore: no file system, so no Windows rename races in view model tests. */
class MemoryPrefsStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val lock = Mutex()
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        lock.withLock { transform(state.value).also { state.value = it } }
}

/** Wraps a real store: the next [failWrites] writes throw IOException (disk full); [failReads] makes every read throw. */
class FlakyStore(
    private val real: DataStore<Preferences> = MemoryPrefsStore(),
    failWrites: Int = 0,
    private val failReads: Boolean = false,
) : DataStore<Preferences> {
    val failWrites = AtomicInteger(failWrites)
    override val data: Flow<Preferences> get() = if (failReads) flow { throw IOException("read failed") } else real.data
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        if (failWrites.getAndUpdate { maxOf(0, it - 1) } > 0) throw IOException("disk full")
        return real.updateData(transform)
    }
}
