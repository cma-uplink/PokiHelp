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
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

/** Where the copies of damaged files are kept. */
fun damagedDir(context: Context) = File(context.filesDir, "damaged")

/**
 * The file behind one store of user data, for when it is damaged: the store then shows an error and saves nothing, so the
 * user would be stuck. [startFresh] is the way out and runs only when they ask for it. Each damaged file is copied to [dir]
 * with the time in its name; the newest [COPIES_KEPT] of this store are kept.
 */
class StoreFile(private val file: File, private val dir: File, private val now: () -> Long = System::currentTimeMillis) {
    constructor(context: Context, name: String) : this(context.preferencesDataStoreFile(name), damagedDir(context))

    private val reads = MutableStateFlow(0)

    /** This store's copies, oldest first. */
    private fun copies(): List<Pair<Long, File>> = dir.listFiles().orEmpty()
        .mapNotNull { f -> f.name.removePrefix("${file.name}-").removeSuffix(".copy").takeIf { f.name.startsWith("${file.name}-") }?.toLongOrNull()?.let { it to f } }
        .sortedBy { it.first }

    /** For [KEEP_LOST_MS] after a Start fresh (also when the clock went back): versions of the lost teams stay, so a restore can bring the teams back to them. */
    fun keepLostVersions(): Boolean = copies().lastOrNull()?.let { now() - it.first < KEEP_LOST_MS } == true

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
                    keepCopy()
                    if (now != null) store.edit { it.remove(key) } else if (!file.delete()) return@withContext false
                }
                reads.update { it + 1 }
                true
            } catch (e: IOException) {
                false
            }
        }

    /** Through a temp file, so a kill halfway never costs a copy; an older copy is never overwritten. Throws when there is no copy. */
    @Throws(IOException::class)
    fun keepCopy() {
        dir.mkdirs()
        var t = now()
        while (File(dir, "${file.name}-$t.copy").exists()) t++
        val aside = File(dir, "${file.name}-$t.copy")
        val tmp = File(aside.path + ".tmp")
        FileOutputStream(tmp).use { out ->
            file.inputStream().use { it.copyTo(out) }
            out.fd.sync()
        }
        Files.move(tmp.toPath(), aside.toPath(), StandardCopyOption.ATOMIC_MOVE)
        // The new copy always stays, even if the clock went back and its time sorts first.
        copies().filter { it.second != aside }.dropLast(COPIES_KEPT - 1).forEach { it.second.delete() }
    }

    private companion object {
        const val COPIES_KEPT = 3
        const val KEEP_LOST_MS = 30L * 24 * 60 * 60 * 1000
    }
}

/** A damaged file starts over empty, but only after [file] kept a copy of it: without the copy the read fails and nothing is replaced. */
internal fun emptyAfterCopy(file: StoreFile) = ReplaceFileCorruptionHandler { file.keepCopy(); emptyPreferences() }

/**
 * A store the app can do without (team versions, drill scores): a damaged file starts over by itself instead of failing every read
 * and write, and its copy goes where Start fresh keeps the others. Otherwise the same as `preferencesDataStore`.
 */
fun startsOverWhenDamaged(name: String): ReadOnlyProperty<Context, DataStore<Preferences>> = object : ReadOnlyProperty<Context, DataStore<Preferences>> {
    @Volatile private var store: DataStore<Preferences>? = null

    override fun getValue(thisRef: Context, property: KProperty<*>): DataStore<Preferences> = store ?: synchronized(this) {
        store ?: thisRef.applicationContext.let { app -> PreferenceDataStoreFactory.create(emptyAfterCopy(StoreFile(app, name))) { app.preferencesDataStoreFile(name) } }.also { store = it }
    }
}
