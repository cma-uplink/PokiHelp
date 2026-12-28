package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineDispatcher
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

enum class BlockKind { POKEMON, MOVE, ITEM }

/** One "Don't suggest": a team species, move or item [id], for the team [teamId] or, when null, for every team. */
@Serializable
data class Block(val kind: BlockKind, val id: String, val teamId: String? = null)

/** The most blocks kept: far more than anyone sets, so a damaged backup can't fill the store. */
const val MAX_BLOCKS = 5_000

data class BlocksState(val blocks: List<Block>, val unreadable: Int = 0, val error: Boolean = false)

val Context.blocksDataStore: DataStore<Prefs> by preferencesDataStore(name = "blocks")

// Defaults written, so a later change of a default never changes what a saved block means.
private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** The "Don't suggest" list, newest last, in the TeamsStore pattern: each entry decoded on its own, unreadable ones kept, never written after a failed read. */
class BlocksStore(private val store: DataStore<Prefs>, private val file: StoreFile? = null, private val io: CoroutineDispatcher = Dispatchers.Default) {
    private val key = stringPreferencesKey("blocks_json")

    private class Decoded(val blocks: List<Block>, val raw: List<JsonElement>)

    val state: Flow<BlocksState> = store.data
        .map { p -> decode(p[key])?.let { BlocksState(it.blocks, it.raw.size) } ?: BlocksState(emptyList(), error = true) }
        .catch { if (it is IOException) emit(BlocksState(emptyList(), error = true)) else throw it }
        .let { file?.rereading(it) ?: it }
        .flowOn(io)

    /** Applies [change] and saves, each block once. False (and nothing saved) when the store can't be read or written, or the list is full. */
    suspend fun update(change: (List<Block>) -> List<Block>): Boolean {
        var saved = false
        try {
            store.editFully { p ->
                val now = decode(p[key]) ?: return@editFully // never overwrite a list we failed to read
                val next = change(now.blocks).distinct()
                if (next.size + now.raw.size > MAX_BLOCKS && next.size > now.blocks.size) return@editFully
                p[key] = json.encodeToString(JsonArray.serializer(), JsonArray(next.map { json.encodeToJsonElement(Block.serializer(), it) } + now.raw))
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
        val (ok, bad) = array.map { it to runCatching { json.decodeFromJsonElement(Block.serializer(), it) }.getOrNull() }.partition { it.second != null }
        return Decoded(ok.mapNotNull { it.second }.distinct(), bad.map { it.first })
    }
}

/** [now] with [block] on: an "every team" block takes the place of the same thing's team blocks, and covers a team's own. */
fun withBlock(now: List<Block>, block: Block): List<Block> {
    val same = now.filter { it.kind == block.kind && it.id == block.id }
    if (same.any { it.teamId == null || it == block }) return now
    return (if (block.teamId == null) now - same.toSet() else now) + block
}
