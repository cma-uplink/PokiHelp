package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.domain.DEFAULT_NATURE
import app.pokihelp.core.domain.Nature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import java.io.IOException
import androidx.datastore.preferences.core.Preferences as Prefs

const val TEAM_SIZE = 6
const val MOVES_PER_SLOT = 4

/**
 * One team member. Ids point into [GameData]; a null species is an empty slot. [moves] always has [MOVES_PER_SLOT] entries.
 * [shiny]: the user's own Pokémon is shiny. [keep]: move places (0-3) the user locked; tips and Use all leave them alone.
 */
@Serializable
data class TeamSlot(
    val speciesId: String? = null,
    val ability: String? = null,
    val item: String? = null,
    val nature: Nature = DEFAULT_NATURE, // a saved Hardy, Docile, Bashful or Quirky loads as Serious (NatureSerializer)
    val sp: Stats = Stats.ZERO,
    val moves: List<String?> = List(MOVES_PER_SLOT) { null },
    val shiny: Boolean = false,
    val keep: Set<Int> = emptySet(),
    val locks: SlotLocks = SlotLocks.NONE,
)

/**
 * What else of a member is locked beside [TeamSlot.keep]: the builder never changes it. Any lock here, and any kept move, also keeps the
 * Pokémon; [pokemon] keeps it with its Mega Stone while the rest of its set may be tuned.
 */
@Serializable
data class SlotLocks(
    val pokemon: Boolean = false, val item: Boolean = false, val ability: Boolean = false, val nature: Boolean = false, val points: Boolean = false,
) {
    companion object { val NONE = SlotLocks() }
}

/** [note] and [folder] have defaults so teams saved before they existed still load. A null [folder] is "No folder". */
@Serializable
data class Team(
    val id: String,
    val name: String,
    val slots: List<TeamSlot> = List(TEAM_SIZE) { TeamSlot() },
    val note: String = "",
    val folder: String? = null,
    /** The main Pokémon the team is built around (its team species); null: the Mega. Ignored once it is off the team. */
    val main: String? = null,
)

val Context.teamsDataStore: DataStore<Prefs> by preferencesDataStore(name = "teams")

/**
 * What the store holds right now. [unreadable] teams (written by another app version, say) are kept on disk untouched.
 * [error]: the store itself couldn't be read; nothing is shown and nothing is written until it can.
 */
data class TeamsState(val teams: List<Team>, val unreadable: Int = 0, val error: Boolean = false)

/** Saved teams as one JSON array in DataStore (spec: no Room). Each team decodes on its own, so one bad entry hides only itself. */
class TeamsStore(
    private val store: DataStore<Prefs>, private val file: StoreFile? = null, private val io: kotlin.coroutines.CoroutineContext = Dispatchers.Default,
    private val clock: () -> Long = System::currentTimeMillis, // when a team changed, for [edited]
) {
    private val key = stringPreferencesKey("teams_json")
    // Beside the list, not in Team: a saved team's JSON and its equality stay as they were (UI wave B18).
    private val editedKey = stringPreferencesKey("teams_edited")
    private val stampsSerializer = MapSerializer(String.serializer(), Long.serializer())
    // Own Json: defaults are written so a later change of a default never changes what a saved team means.
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private class Decoded(val teams: List<Team>, val raw: List<JsonElement>)

    val teams: Flow<TeamsState> = store.data
        .map { p -> decode(p[key])?.let { TeamsState(it.teams, it.raw.size) } ?: TeamsState(emptyList(), error = true) }
        // Never a ReplaceFileCorruptionHandler: it would wipe every team. A read failure shows the error state instead.
        .catch { if (it is IOException) emit(TeamsState(emptyList(), error = true)) else throw it }
        .let { file?.rereading(it) ?: it }
        .flowOn(io) // every team decodes per change: off the main thread

    /** When each team last changed (epoch ms, by id); a team not changed since this was added has no entry. Never fails: empty instead. */
    val edited: Flow<Map<String, Long>> = store.data.map { decodeStamps(it[editedKey]) }
        .catch { if (it is IOException) emit(emptyMap()) else throw it }
        .distinctUntilChanged()
        .flowOn(io)

    private fun decodeStamps(raw: String?): Map<String, Long> =
        raw?.let { runCatching { json.decodeFromString(stampsSerializer, it) }.getOrNull() }.orEmpty()

    /**
     * Applies [change] to the readable teams and saves; unreadable entries are written back as they were, after the
     * readable ones (their order among themselves is kept, their place in the list is not). False when nothing was saved.
     */
    suspend fun update(change: (List<Team>) -> List<Team>): Boolean {
        var saved = false
        try {
            store.editFully(io) { p ->
                val now = decode(p[key]) ?: return@editFully // never overwrite a list we failed to read
                val next = change(now.teams)
                val out = next.map { json.encodeToJsonElement(Team.serializer(), it) } + now.raw
                p[key] = json.encodeToString(JsonArray.serializer(), JsonArray(out))
                p[editedKey] = json.encodeToString(stampsSerializer, editedStamps(now.teams, next, decodeStamps(p[editedKey]), clock()))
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
        val (ok, bad) = array.map { it to runCatching { json.decodeFromJsonElement(Team.serializer(), it) }.getOrNull() }.partition { it.second != null }
        return Decoded(ok.map { it.second!! }, bad.map { it.first })
    }
}

/** Each team of [after] with its last-changed time: [now] when it is new or differs from [before], else its old stamp (none if it had none). */
internal fun editedStamps(before: List<Team>, after: List<Team>, stamps: Map<String, Long>, now: Long): Map<String, Long> {
    val old = before.associateBy { it.id }
    return after.mapNotNull { t -> (if (old[t.id] == t) stamps[t.id] else now)?.let { t.id to it } }.toMap()
}
