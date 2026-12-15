package app.pokihelp.feature.tracker

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.data.GameJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.IOException

val Context.trackerDataStore: DataStore<Preferences> by preferencesDataStore(name = "tracker")

/** The stored session: none, one, one this version can't read ([unreadable], kept until a new battle replaces it), or a failed read. */
data class TrackerLoad(val session: TrackerSession?, val unreadable: Boolean = false, val error: Boolean = false)

private val json = Json(GameJson) { encodeDefaults = true }

fun encodeSession(s: TrackerSession): String = json.encodeToString(TrackerSession.serializer(), s)
fun decodeSession(text: String): TrackerSession? = try { json.decodeFromString(TrackerSession.serializer(), text) } catch (e: IllegalArgumentException) { null }

/** Spec 9: DataStore `tracker`, key `session_json`, one [TrackerSession]. Nothing is written after a failed read. */
class TrackerStore(private val store: DataStore<Preferences>) {
    private val key = stringPreferencesKey("session_json")

    val session: Flow<TrackerLoad> = store.data
        .map { p -> p[key]?.let { text -> decodeSession(text)?.let { TrackerLoad(it) } ?: TrackerLoad(null, unreadable = true) } ?: TrackerLoad(null) }
        .catch { if (it is IOException) emit(TrackerLoad(null, error = true)) else throw it }

    /** Saves [s], or clears the session when null. False when the disk failed. */
    suspend fun save(s: TrackerSession?): Boolean = try {
        store.edit { p -> if (s == null) p.remove(key) else p[key] = encodeSession(s) }
        true
    } catch (e: IOException) {
        false
    }
}
