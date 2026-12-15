package app.pokihelp.core.data.pro

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.TeamSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import java.io.IOException
import java.security.MessageDigest
import androidx.datastore.preferences.core.Preferences as Prefs

enum class MatchResult(val label: String) { WIN("Win"), LOSS("Loss"), TIE("Tie") }
enum class MatchSource { MANUAL, TRACKER, REPLAY }

/** What was seen of one opposing Pokémon. Speeds are the narrowed range when known. */
@Serializable
data class Reveal(val speciesId: String, val item: String? = null, val ability: String? = null,
                  val moves: List<String> = emptyList(), val speedMin: Int? = null, val speedMax: Int? = null)

@Serializable
data class MatchRecord(
    val id: String,
    val at: Long,                          // epoch ms, the battle's start
    val format: BattleFormat,
    val result: MatchResult,
    val teamId: String? = null,            // a saved team, or null
    val teamName: String = "",
    val teamHash: String = "",             // teamHash(slots) at the time; groups team versions
    val myBrought: List<String> = emptyList(),   // species ids
    val myLeads: List<String> = emptyList(),
    val oppPreview: List<String> = emptyList(),  // up to 6 species ids
    val oppBrought: List<String> = emptyList(),
    val oppLeads: List<String> = emptyList(),
    val reveals: List<Reveal> = emptyList(),
    val oppName: String = "",              // optional, typed by the user; stays on the phone
    val rating: Int? = null,               // the user's rating after the battle, optional
    val note: String = "",
    val source: MatchSource = MatchSource.MANUAL,
    val setId: String? = null,             // Bo3: same id for games of one set
    val game: Int? = null,                 // Bo3: 1..3
    val replayId: String? = null,
)

// Defaults written, so a later change of a default never changes what a saved record or a hash means.
private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Short content hash of a team's six slots: SHA-1 of their canonical JSON (GameJson, encodeDefaults), first 12 hex chars. */
fun teamHash(slots: List<TeamSlot>): String {
    val text = json.encodeToString(ListSerializer(TeamSlot.serializer()), slots)
    return MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(12)
}

const val MAX_MATCHES = 3000
data class MatchLogState(val matches: List<MatchRecord>, val unreadable: Int = 0, val error: Boolean = false)
val Context.matchesDataStore: DataStore<Prefs> by preferencesDataStore(name = "matches")

/** TeamsStore pattern: key "matches_json", each entry decoded on its own, unreadable kept, never written after a failed read.
 *  Newest first. Adding past MAX_MATCHES drops the oldest readable entries. */
class MatchLogStore(private val store: DataStore<Prefs>) {
    private val key = stringPreferencesKey("matches_json")

    private class Decoded(val matches: List<MatchRecord>, val raw: List<JsonElement>)

    val state: Flow<MatchLogState> = store.data
        .map { p -> decode(p[key])?.let { MatchLogState(newestFirst(it.matches), it.raw.size) } ?: MatchLogState(emptyList(), error = true) }
        // Never a corruption handler that resets: it would wipe every match. A read failure shows the error state instead.
        .catch { if (it is IOException) emit(MatchLogState(emptyList(), error = true)) else throw it }

    /** Applies [change] to the readable matches and saves, newest first, capped; unreadable entries are written back after them. */
    suspend fun update(change: (List<MatchRecord>) -> List<MatchRecord>): Boolean {
        var saved = false
        try {
            store.edit { p ->
                val now = decode(p[key]) ?: return@edit // never overwrite a list we failed to read
                val kept = newestFirst(change(now.matches)).take((MAX_MATCHES - now.raw.size).coerceAtLeast(0))
                val out = kept.map { json.encodeToJsonElement(MatchRecord.serializer(), it) } + now.raw
                p[key] = json.encodeToString(JsonArray.serializer(), JsonArray(out))
                saved = true
            }
        } catch (e: IOException) {
            return false
        }
        return saved
    }

    private fun newestFirst(list: List<MatchRecord>) = list.sortedByDescending { it.at } // stable: same time keeps its order

    /** Null when the stored text isn't a JSON array at all. */
    private fun decode(raw: String?): Decoded? {
        if (raw == null) return Decoded(emptyList(), emptyList())
        val array = runCatching { json.parseToJsonElement(raw) as JsonArray }.getOrNull() ?: return null
        val (ok, bad) = array.map { it to runCatching { json.decodeFromJsonElement(MatchRecord.serializer(), it) }.getOrNull() }.partition { it.second != null }
        return Decoded(ok.map { it.second!! }, bad.map { it.first })
    }
}
