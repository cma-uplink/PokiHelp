package app.pokihelp.feature.meta

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.io.IOException

// Only the New marks live here: a corrupt file starts over empty instead of failing every read and write.
val Context.watchlistDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "watchlist", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** What a team's watchlist looked like the last time it was shown: the usage version and the threat ids (spec 6.11 step 5). */
data class WatchSeen(val version: Long, val ids: Set<String>)

/** DataStore `watchlist`: `seen_<key>` (usage version) and `seen_ids_<key>` (the rows then); [key] is [seenKey] (format and team). A failed read or write only loses the New marks. */
class WatchlistStore(private val store: DataStore<Preferences>) {
    suspend fun seen(key: String): WatchSeen? = try {
        val p = store.data.first()
        p[longPreferencesKey("seen_$key")]?.let { WatchSeen(it, p[stringSetPreferencesKey("seen_ids_$key")].orEmpty()) }
    } catch (e: IOException) {
        null
    }

    suspend fun markSeen(key: String, seen: WatchSeen) {
        try {
            store.edit { it[longPreferencesKey("seen_$key")] = seen.version; it[stringSetPreferencesKey("seen_ids_$key")] = seen.ids }
        } catch (e: IOException) {
        }
    }
}
