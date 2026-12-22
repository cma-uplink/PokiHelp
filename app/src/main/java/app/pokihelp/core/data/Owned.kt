package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
import androidx.datastore.preferences.core.Preferences as Prefs

/** One saved build of an owned Pokémon. [slot] is a full team slot; slot.speciesId equals the entry's speciesId. */
@Serializable
data class OwnedBuild(val id: String, val label: String = "", val slot: TeamSlot)

/** A Pokémon the user owns. [speciesId] is always [ownedKey]: a team species, never a Mega or battle-only forme. */
@Serializable
data class OwnedEntry(val speciesId: String, val builds: List<OwnedBuild> = emptyList(), val addedAt: Long = 0L, val shiny: Boolean = false)

/** Megas and battle-only formes are owned through their base species; regional forms and Rotom forms are their own. */
fun ownedKey(species: Species): String =
    if (species.isMega || species.isBattleOnly) species.baseSpecies.let { TEAM_FORM_OF_BASE[it] ?: it } else species.id

/**
 * Bases the data names but does not list: Mega Floette's base is "floette", yet the team form is Floette-Eternal.
 * shortcut: one hand-kept entry; drop it when the data pipeline sets floettemega.baseSpecies = "floetteeternal".
 */
private val TEAM_FORM_OF_BASE = mapOf("floette" to "floetteeternal")

/** Same shape as TeamsState: unreadable entries stay on disk untouched; [error] means nothing is shown or written. */
data class CollectionState(val entries: List<OwnedEntry>, val unreadable: Int = 0, val error: Boolean = false) {
    val ids: Set<String> = entries.mapTo(HashSet()) { it.speciesId }
}

val Context.collectionDataStore: DataStore<Prefs> by preferencesDataStore(name = "collection")

/** One JSON array under key "owned_json", each entry decoded on its own (TeamsStore pattern, same Json settings). */
class CollectionStore(private val store: DataStore<Prefs>, private val file: StoreFile? = null, private val io: kotlin.coroutines.CoroutineContext = Dispatchers.Default) {
    private val key = stringPreferencesKey("owned_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private class Decoded(val entries: List<OwnedEntry>, val raw: List<JsonElement>)

    val state: Flow<CollectionState> = store.data
        .map { p -> decode(p[key])?.let { CollectionState(it.entries, it.raw.size) } ?: CollectionState(emptyList(), error = true) }
        .catch { if (it is IOException) emit(CollectionState(emptyList(), error = true)) else throw it }
        .let { file?.rereading(it) ?: it }
        .flowOn(io) // every entry decodes per change: off the main thread

    /** Read-change-write in one edit; never writes over a list it failed to read. False when nothing was saved. */
    suspend fun update(change: (List<OwnedEntry>) -> List<OwnedEntry>): Boolean {
        var saved = false
        try {
            store.editFully(io) { p ->
                val now = decode(p[key]) ?: return@editFully
                val out = change(now.entries).map { json.encodeToJsonElement(OwnedEntry.serializer(), it) } + now.raw
                p[key] = json.encodeToString(JsonArray.serializer(), JsonArray(out))
                saved = true
            }
        } catch (e: IOException) {
            return false
        }
        return saved
    }

    /** At the user's word only: keeps the damaged file aside and starts empty. False when nothing was changed. */
    suspend fun startFresh(): Boolean = file?.startFresh(store, key) { decode(it) != null } ?: false

    /** Null when the stored text isn't a JSON array at all. */
    private fun decode(raw: String?): Decoded? {
        if (raw == null) return Decoded(emptyList(), emptyList())
        val array = runCatching { json.parseToJsonElement(raw) as JsonArray }.getOrNull() ?: return null
        val (ok, bad) = array.map { it to runCatching { json.decodeFromJsonElement(OwnedEntry.serializer(), it) }.getOrNull() }.partition { it.second != null }
        return Decoded(ok.map { it.second!! }, bad.map { it.first })
    }
}
