package app.pokihelp.feature.ranked

import kotlinx.coroutines.CoroutineDispatcher
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.data.StoreFile
import app.pokihelp.core.data.editFully
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import java.io.IOException
import java.time.LocalDate
import androidx.datastore.preferences.core.Preferences as Prefs

enum class GoalKind(val label: String) { RATING("Rating"), RANK("Rank"), WINS("Wins"), MATCHES("Matches"), WIN_RATE("Win rate") }

/**
 * [target]: a rating, a rank, a count, or a percent (WIN_RATE). A RANK goal saved by 0.51 and older has its text in [label] and no target: a
 * text that is one number is read as the target ([rankTarget]), words ("Master") stay and are ticked [done] by hand.
 */
@Serializable
data class Goal(val id: String, val kind: GoalKind, val target: Int = 0, val label: String = "", val done: Boolean = false)

@Serializable
data class RatingPoint(val at: Long, val value: Int)

/**
 * Spec 9. [start] and [end] are local dates, yyyy-MM-dd, both days included. [ranks]: the places logged, a lower one is better.
 * [cheered]: the page has shown "All goals reached" for the goals as they are.
 */
@Serializable
data class Season(
    val id: String, val name: String, val start: String, val end: String,
    val goals: List<Goal> = emptyList(), val ratings: List<RatingPoint> = emptyList(), val reminder: Boolean = false,
    val ranks: List<RatingPoint> = emptyList(), val cheered: Boolean = false,
) {
    val startDate: LocalDate get() = LocalDate.parse(start)
    val endDate: LocalDate get() = LocalDate.parse(end)

    /** Real dates in order. Anything else counts as unreadable: date sums on a far-off year throw, on every visit. */
    val hasGoodDates: Boolean get() = runCatching { seasonDatesProblem(startDate, endDate) == null }.getOrDefault(false)
}

data class SeasonsState(val seasons: List<Season>, val unreadable: Int = 0, val error: Boolean = false)

val Context.seasonsDataStore: DataStore<Prefs> by preferencesDataStore(name = "seasons")

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** TeamsStore pattern: key "seasons_json", each entry decoded on its own, unreadable kept, never written after a failed read. */
class SeasonStore(private val store: DataStore<Prefs>, private val file: StoreFile? = null, private val io: CoroutineDispatcher = Dispatchers.Default) {
    private val key = stringPreferencesKey("seasons_json")

    private class Decoded(val seasons: List<Season>, val raw: List<JsonElement>)

    val state: Flow<SeasonsState> = store.data
        .map { p -> decode(p[key])?.let { SeasonsState(it.seasons, it.raw.size) } ?: SeasonsState(emptyList(), error = true) }
        // Never a corruption handler that resets: it would wipe every season. A read failure shows the error state instead.
        .catch { if (it is IOException) emit(SeasonsState(emptyList(), error = true)) else throw it }
        .let { file?.rereading(it) ?: it }
        .flowOn(io)

    /** Applies [change] to the readable seasons and saves; unreadable entries are written back after them. False when nothing was saved. */
    suspend fun update(change: (List<Season>) -> List<Season>): Boolean {
        var saved = false
        try {
            store.editFully { p ->
                val now = decode(p[key]) ?: return@editFully // never overwrite a list we failed to read
                val out = change(now.seasons).map { json.encodeToJsonElement(Season.serializer(), it) } + now.raw
                p[key] = json.encodeToString(JsonArray.serializer(), JsonArray(out))
                saved = true
            }
        } catch (e: IOException) {
            return false
        }
        return saved
    }

    private val seededKey = booleanPreferencesKey("seeded")

    /**
     * The first visit's default season: added only when the store was never seeded and holds nothing, then marked seeded, so
     * deleting every season later never brings one back. An unreadable store is left alone. True when a season was added.
     */
    suspend fun seedOnce(make: () -> Season): Boolean {
        var added = false
        try {
            store.editFully { p ->
                if (p[seededKey] == true) return@editFully
                val now = decode(p[key]) ?: return@editFully
                if (now.seasons.isEmpty() && now.raw.isEmpty()) {
                    p[key] = json.encodeToString(JsonArray.serializer(), JsonArray(listOf(json.encodeToJsonElement(Season.serializer(), make()))))
                    added = true
                }
                p[seededKey] = true
            }
        } catch (e: IOException) {
            return false
        }
        return added
    }

    /** At the user's word only: keeps the damaged file aside and starts empty. False when nothing was changed. */
    suspend fun startFresh(): Boolean = file?.startFresh(store, key) { decode(it) != null } ?: false

    /** Null when the stored text isn't a JSON array. An entry with impossible dates counts as unreadable. */
    private fun decode(raw: String?): Decoded? {
        if (raw == null) return Decoded(emptyList(), emptyList())
        val array = runCatching { json.parseToJsonElement(raw) as JsonArray }.getOrNull() ?: return null
        val (ok, bad) = array.map { e ->
            e to runCatching { json.decodeFromJsonElement(Season.serializer(), e) }.getOrNull()?.takeIf { it.hasGoodDates }
        }.partition { it.second != null }
        return Decoded(ok.map { it.second!! }, bad.map { it.first })
    }
}
