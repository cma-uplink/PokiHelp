package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The file behind one store of user data, for when it is damaged: the store then shows an error and saves nothing, so the
 * user would be stuck. [startFresh] is the way out and runs only when they ask for it. [aside] keeps the newest damaged copy.
 */
class StoreFile(private val file: File, private val aside: File) {
    constructor(context: Context, name: String) : this(context.preferencesDataStoreFile(name), File(context.filesDir, "damaged/$name.preferences_pb"))

    private val reads = MutableStateFlow(0)

    /** True once this store was started fresh: a damaged copy is kept. */
    val hasCopy: Boolean get() = aside.exists()

    /** [flow] read again after each [startFresh] (a flow that failed has ended and would never show the empty store). */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> rereading(flow: Flow<T>): Flow<T> = reads.flatMapLatest { flow }

    /**
     * Copies the damaged file aside, then empties it: only [key] when the rest of the file is fine, else the whole file.
     * A store that [readable] accepts is left alone. False when nothing was changed (it couldn't be copied or emptied).
     */
    suspend fun startFresh(store: DataStore<Preferences>, key: Preferences.Key<String>, readable: (String?) -> Boolean): Boolean =
        withContext(NonCancellable + Dispatchers.IO) {
            try {
                val now = try { store.data.first() } catch (e: CorruptionException) { null }
                if (now == null || !readable(now[key])) {
                    copyAside()
                    if (now != null) store.edit { it.remove(key) } else if (!file.delete()) return@withContext false
                }
                reads.update { it + 1 }
                true
            } catch (e: IOException) {
                false
            }
        }

    /** Through a temp file, so a kill halfway never costs the older copy. */
    private fun copyAside() {
        aside.parentFile?.mkdirs()
        val tmp = File(aside.path + ".tmp")
        FileOutputStream(tmp).use { out ->
            file.inputStream().use { it.copyTo(out) }
            out.fd.sync()
        }
        Files.move(tmp.toPath(), aside.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
