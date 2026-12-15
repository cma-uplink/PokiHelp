package app.pokihelp.feature.meta

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.io.IOException

val Context.watchlistDataStore: DataStore<Preferences> by preferencesDataStore(name = "watchlist")

/** What a team's watchlist looked like the last time it was shown: the usage version and the threat ids (spec 6.11 step 5). */
data class WatchSeen(val version: Long, val ids: Set<String>)

/** DataStore `watchlist`: `seen_<teamId>` (usage version) and `seen_ids_<teamId>` (the rows then). A failed read or write only loses the New marks. */
class WatchlistStore(private val store: DataStore<Preferences>) {
    suspend fun seen(teamId: String): WatchSeen? = try {
        val p = store.data.first()
        p[longPreferencesKey("seen_$teamId")]?.let { WatchSeen(it, p[stringSetPreferencesKey("seen_ids_$teamId")].orEmpty()) }
    } catch (e: IOException) {
        null
    }

    suspend fun markSeen(teamId: String, seen: WatchSeen) {
        try {
            store.edit { it[longPreferencesKey("seen_$teamId")] = seen.version; it[stringSetPreferencesKey("seen_ids_$teamId")] = seen.ids }
        } catch (e: IOException) {
        }
    }
}
