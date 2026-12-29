package app.pokihelp.core.data.pro

import kotlinx.coroutines.CoroutineDispatcher
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.StoreFile
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.editFully
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.isNeutral
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import java.io.IOException
import java.security.MessageDigest
import androidx.datastore.preferences.core.Preferences as Prefs

enum class MatchResult(val label: String) { WIN("Win"), LOSS("Loss"), TIE("Tie") }
/** REPLAY is legacy: replay review was removed, but matches saved from it still load, show and restore from backups. Nothing creates it now. */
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
    val teamHash: String = "",             // teamHash(slots) at the time: the exact six, nature and Stat Points too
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
    val replayId: String? = null,          // legacy: set only on matches saved by the removed replay review
    val versionKey: String = "",           // versionKey(slots) at the time; groups team versions. Empty on older matches until linkVersions finds theirs
    val fixedVersion: String = "",         // versionKey of the team after "Fix what beat you" was applied for this loss; empty until then
)

// Defaults written, so a later change of a default never changes what a saved record means.
private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/**
 * Short content hash of a team's six slots: SHA-1 of their canonical JSON (GameJson), first 12 hex chars. Canonical = an
 * explicit projection of the build fields (species, ability, item, nature, SP, moves), so a field added to [TeamSlot] later
 * never changes the hash of a stored team. Empty slots count. Every neutral nature hashes as "HARDY", the old default: teams
 * saved before Serious replaced it (Champions has no Hardy) keep their hash.
 */
fun teamHash(slots: List<TeamSlot>): String = shortHash(buildJsonArray {
    slots.forEach { s ->
        addJsonArray {
            add(s.speciesId); add(s.ability); add(s.item); add(if (s.nature.isNeutral) "HARDY" else s.nature.name)
            addJsonArray { Stat.entries.forEach { add(s.sp[it]) } }
            addJsonArray { s.moves.forEach { add(it) } }
        }
    }
})

/**
 * The team version a match counts for: like [teamHash] without nature and Stat Points, so a new Pokémon, move, item or ability
 * starts a new record and a new spread does not. The order of the members and of their moves says nothing about the team, so
 * both are sorted first.
 */
fun versionKey(slots: List<TeamSlot>): String {
    val members = slots.map { s ->
        buildJsonArray {
            add(s.speciesId); add(s.ability); add(s.item)
            addJsonArray { s.moves.sortedBy { it.orEmpty() }.forEach { add(it) } }
        }
    }
    return shortHash(JsonArray(members.sortedBy { it.toString() }))
}

private fun shortHash(canonical: JsonArray): String {
    val text = GameJson.encodeToString(JsonArray.serializer(), canonical)
    return MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(12)
}

const val MAX_MATCHES = 3000
data class MatchLogState(val matches: List<MatchRecord>, val unreadable: Int = 0, val error: Boolean = false)
val Context.matchesDataStore: DataStore<Prefs> by preferencesDataStore(name = "matches")

/** TeamsStore pattern: key "matches_json", each entry decoded on its own, unreadable kept, never written after a failed read.
 *  Newest first. Adding past MAX_MATCHES drops the oldest readable entries. */
class MatchLogStore(private val store: DataStore<Prefs>, private val file: StoreFile? = null, private val io: CoroutineDispatcher = Dispatchers.Default) {
    private val key = stringPreferencesKey("matches_json")

    private class Decoded(val matches: List<MatchRecord>, val raw: List<JsonElement>)

    val state: Flow<MatchLogState> = store.data
        .map { p -> decode(p[key])?.let { MatchLogState(newestFirst(it.matches), it.raw.size) } ?: MatchLogState(emptyList(), error = true) }
        // Never a corruption handler that resets: it would wipe every match. A read failure shows the error state instead.
        .catch { if (it is IOException) emit(MatchLogState(emptyList(), error = true)) else throw it }
        .let { file?.rereading(it) ?: it }
        .flowOn(io) // up to 3,000 entries decode per change: off the main thread

    /**
     * Applies [change] to the readable matches and saves, newest first, capped; unreadable entries are written back after them.
     * False (and nothing saved) when the store can't be read or written, or when the cap would drop a record [change] added
     * or changed.
     * Fields a newer app version wrote that this version doesn't know are not kept (same as TeamsStore).
     */
    suspend fun update(change: (List<MatchRecord>) -> List<MatchRecord>): Boolean {
        var saved = false
        try {
            store.editFully { p ->
                val now = decode(p[key]) ?: return@editFully // never overwrite a list we failed to read
                val changed = newestFirst(change(now.matches))
                val kept = changed.take((MAX_MATCHES - now.raw.size).coerceAtLeast(0))
                val before = now.matches.associateBy { it.id }
                // Only untouched old records may fall off the end: a record [change] added or edited (say, re-dated older
                // than all) must never be dropped while the call reports success.
                if (changed.drop(kept.size).any { before[it.id] != it }) return@editFully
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

    /** At the user's word only: keeps the damaged file aside and starts empty. False when nothing was changed. */
    suspend fun startFresh(): Boolean = file?.startFresh(store, key) { decode(it) != null } ?: false

    /** Null when the stored text isn't a JSON array at all. */
    private fun decode(raw: String?): Decoded? {
        if (raw == null) return Decoded(emptyList(), emptyList())
        val array = runCatching { json.parseToJsonElement(raw) as JsonArray }.getOrNull() ?: return null
        val (ok, bad) = array.map { it to runCatching { json.decodeFromJsonElement(MatchRecord.serializer(), it) }.getOrNull() }.partition { it.second != null }
        return Decoded(ok.map { it.second!! }, bad.map { it.first })
    }
}
