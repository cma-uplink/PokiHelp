package app.pokihelp.core.data

import kotlinx.coroutines.CoroutineDispatcher
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import androidx.datastore.preferences.core.Preferences as Prefs

const val HISTORY_UNNAMED_MAX = 40
const val HISTORY_NAMED_MAX = 20
const val HISTORY_DEBOUNCE_MS = 4_000L
const val VERSION_LABEL_MAX = 30

/** A corrupt history file starts empty rather than failing every read; only history lives in it, never the teams. */
internal fun historyCorruptionHandler() = ReplaceFileCorruptionHandler { emptyPreferences() }

val Context.teamHistoryDataStore: DataStore<Prefs> by preferencesDataStore(name = "team_history", corruptionHandler = historyCorruptionHandler())

/**
 * The newest version's `at` in a stored history (a JSON array of [TeamVersion], oldest first) without parsing it: the last `"at":`
 * key in the text, as no type inside a [TeamVersion] has an `at` of its own and a quote inside a string is always escaped. Null when
 * the text doesn't look like such an array or the key isn't a whole number; the caller then parses the whole text.
 */
fun lastVersionAt(raw: String): Long? {
    if (!raw.startsWith('[') || !raw.endsWith(']')) return null
    val key = raw.lastIndexOf("\"at\":")
    if (key <= 0 || raw[key - 1] != '{' && raw[key - 1] != ',') return null
    var i = key + 5
    val start = i
    while (i < raw.length && raw[i].isDigit()) i++
    if (i == start || i - start > 18 || i < raw.length && raw[i] != ',' && raw[i] != '}') return null
    return raw.substring(start, i).toLong()
}

/** Versions oldest first. [error]: the history couldn't be read (nothing is lost: the team itself is in the teams store). */
data class HistoryState(val versions: List<TeamVersion>, val error: Boolean = false)

/** Versions by team id; not [complete] when some couldn't be read. */
data class VersionsRead(val versions: Map<String, List<TeamVersion>>, val complete: Boolean)

/** What a restore did: versions [added], and those with no room under the limits. */
data class VersionsMerged(val added: Int, val noRoom: Int)

enum class NameResult { SAVED, FULL, FAILED }

/**
 * Saved versions of each team (spec 10.1-10.2): DataStore key `h_<teamId>`, a JSON array of [TeamVersion] oldest first,
 * each entry decoded on its own (a bad entry is skipped and dropped on the next write). Keeps the newest
 * [HISTORY_UNNAMED_MAX] unnamed versions and every named one. A value that is not a JSON array at all is moved aside to
 * `bad_h_<teamId>` before a fresh list is written, so nothing is overwritten unread. No call ever throws but cancellation.
 */
class TeamHistoryStore(
    private val store: DataStore<Prefs>,
    teams: Flow<TeamsState>,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val debounceMs: Long = HISTORY_DEBOUNCE_MS,
    private val keepOrphans: suspend () -> Boolean = { false },
    private val io: CoroutineDispatcher = Dispatchers.Default,
) : TeamHistoryRecorder {
    /** The app's store; lets AppContainer wire it in one line. */
    constructor(context: Context, teams: Flow<TeamsState>, scope: CoroutineScope, keepOrphans: suspend () -> Boolean) :
        this(context.teamHistoryDataStore, teams, scope, keepOrphans = keepOrphans)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val waiting = HashMap<String, Job>() // debounced edits by team id; guarded by itself

    init {
        // Orphans: history of teams that no longer exist. Skipped when any team couldn't be read (its id is unknown)
        // and for a while after the teams were started fresh ([keepOrphans]): a backup may still bring those teams back.
        scope.launch {
            // First, as it can wait: a team made meanwhile must be among the teams read below.
            if (keepOrphans()) return@launch
            val s = try { teams.first() } catch (e: CancellationException) { throw e } catch (e: Exception) { return@launch }
            if (s.error || s.unreadable > 0) return@launch
            dropLost(s.teams.mapTo(HashSet()) { it.id })
        }
    }

    /** Removes the history of every team not in [ids], which must be all the teams there are. False when not saved. */
    suspend fun dropLost(ids: Set<String>): Boolean {
        fun lost(p: Prefs) = p.asMap().keys.filter { k -> teamOf(k.name)?.let { it !in ids } == true }
        if (runCatching { lost(store.data.first()) }.getOrNull()?.isEmpty() == true) return true // nothing to write
        return write { p -> lost(p).forEach { p.remove(it) } }
    }

    /** When each team's newest version was saved, by team id: Home shows the team edited last first. Empty when it can't be read. */
    val editedAt: Flow<Map<String, Long>> = store.data
        .map { p ->
            p.asMap().entries.mapNotNull { (k, raw) ->
                if (!k.name.startsWith("h_")) return@mapNotNull null
                // The quick scan first: a full parse of every team's history held up Home's first picture at app start.
                val at = lastVersionAt(raw as String)
                    ?: runCatching { (json.parseToJsonElement(raw) as JsonArray).last().jsonObject.getValue("at").jsonPrimitive.long }.getOrNull()
                at?.let { k.name.removePrefix("h_") to it }
            }.toMap()
        }
        .catch { if (it is IOException) emit(emptyMap()) else throw it }
        .distinctUntilChanged().flowOn(io)

    fun versions(teamId: String): Flow<HistoryState> = store.data
        .map { p -> decode(p[key(teamId)])?.let { HistoryState(it) } ?: HistoryState(emptyList(), error = true) }
        .catch { if (it is IOException) emit(HistoryState(emptyList(), error = true)) else throw it }

    /** Records [team] once edits stop for [debounceMs], when it differs from the newest version. */
    override fun onEdited(team: Team) {
        synchronized(waiting) {
            waiting.remove(team.id)?.cancel()
            lateinit var job: Job
            job = scope.launch {
                delay(debounceMs)
                synchronized(waiting) { if (waiting[team.id] === job) waiting.remove(team.id) } // a newer edit no longer cancels this write
                change(team.id) { list -> if (same(list.lastOrNull()?.team, team)) list else list + version(team, "edit") }
            }
            waiting[team.id] = job
        }
    }

    override fun onOpened(team: Team) {
        scope.launch { change(team.id) { if (it.isEmpty()) listOf(version(team, "opened")) else it } }
    }

    /**
     * Saves [current] as "before-restore" (when it differs from the newest version) and the restored team as "restore",
     * in one write. Returns the team to apply ([version]'s team with [current]'s id and folder), or null when the history
     * couldn't be saved: then nothing should change, so the current team is never lost.
     */
    suspend fun restore(current: Team, version: TeamVersion): Team? {
        val restored = version.team.copy(id = current.id, folder = current.folder)
        synchronized(waiting) { waiting.remove(current.id)?.cancel() } // [current] already holds that pending edit
        val ok = change(current.id) { list ->
            val before = if (same(list.lastOrNull()?.team, current)) list else list + version(current, "before-restore")
            before + version(restored, "restore")
        }
        return restored.takeIf { ok }
    }

    /** Names a version, or unnames it when [label] is blank. FULL when [HISTORY_NAMED_MAX] versions are named already. */
    suspend fun rename(teamId: String, versionId: String, label: String?): NameResult {
        val clean = label?.trim()?.take(VERSION_LABEL_MAX)?.ifEmpty { null }
        var full = false
        val ok = change(teamId) { list ->
            val target = list.firstOrNull { it.id == versionId }
            when {
                target == null -> list
                clean != null && target.label == null && list.count { it.label != null } >= HISTORY_NAMED_MAX -> list.also { full = true }
                else -> list.map { if (it.id == versionId) it.copy(label = clean) else it }
            }
        }
        return when { full -> NameResult.FULL; ok -> NameResult.SAVED; else -> NameResult.FAILED }
    }

    /** The stored versions of [teamIds] (null: of every team) for a backup; teams without any are left out. */
    suspend fun all(teamIds: List<String>?): VersionsRead = try {
        val p = store.data.first()
        var complete = true
        val ids = teamIds ?: p.asMap().keys.mapNotNull { k -> k.name.takeIf { it.startsWith("h_") }?.let(::teamOf) }
        val out = ids.associateWith { id ->
            val raw = p[key(id)]
            val list = decode(raw)
            if (list == null || raw != null && list.size < (json.parseToJsonElement(raw) as JsonArray).size) complete = false
            list.orEmpty()
        }
        VersionsRead(out.filterValues { it.isNotEmpty() }, complete)
    } catch (e: IOException) {
        VersionsRead(emptyMap(), complete = false)
    }

    /**
     * Adds the versions of a backup that aren't here, all teams in one edit. This phone's versions always stay; only the
     * newest of the backup that fit under the limits are added. Null when they couldn't be saved.
     */
    suspend fun merge(restored: Map<String, List<TeamVersion>>): VersionsMerged? {
        var added = 0
        var noRoom = 0
        val ok = write { p ->
            restored.forEach { (id, theirs) ->
                change(p, id) { mine ->
                    val new = theirs.filter { r -> mine.none { it.id == r.id } }.distinctBy { it.id }.sortedByDescending { it.at }
                    fun fit(named: Boolean, max: Int) =
                        new.filter { (it.label != null) == named }.take((max - mine.count { (it.label != null) == named }).coerceAtLeast(0))
                    val kept = fit(true, HISTORY_NAMED_MAX) + fit(false, HISTORY_UNNAMED_MAX)
                    added += kept.size
                    noRoom += new.size - kept.size
                    (mine + kept).sortedBy { it.at }
                }
            }
        }
        return if (ok) VersionsMerged(added, noRoom) else null
    }

    private fun version(team: Team, kind: String) = TeamVersion(newId(), clock(), team, kind = kind)

    /** Read-change-write of one team's list in one edit. False when it couldn't be saved. */
    private suspend fun change(teamId: String, f: (List<TeamVersion>) -> List<TeamVersion>): Boolean = write { change(it, teamId, f) }

    private fun change(p: MutablePreferences, teamId: String, f: (List<TeamVersion>) -> List<TeamVersion>) {
        val k = key(teamId)
        val raw = p[k]
        val list = decode(raw) ?: emptyList<TeamVersion>().also {
            val bad = stringPreferencesKey("bad_${k.name}")
            if (p[bad] == null) p[bad] = raw!! // keep the unreadable text, never overwrite it unread
        }
        val out = cap(f(list))
        if (out.isEmpty()) p.remove(k) else p[k] = json.encodeToString(JsonArray.serializer(), JsonArray(out.map { json.encodeToJsonElement(TeamVersion.serializer(), it) }))
    }

    private suspend fun write(block: (MutablePreferences) -> Unit): Boolean = try {
        store.editFully(change = block)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    /** Null when the stored text isn't a JSON array at all; bad entries are skipped. */
    private fun decode(raw: String?): List<TeamVersion>? {
        if (raw == null) return emptyList()
        val array = runCatching { json.parseToJsonElement(raw) as JsonArray }.getOrNull() ?: return null
        return array.mapNotNull { runCatching { json.decodeFromJsonElement(TeamVersion.serializer(), it) }.getOrNull() }
    }

    private companion object {
        fun key(teamId: String) = stringPreferencesKey("h_$teamId")
        /** The team id of a history key (`h_<id>` or its moved-aside `bad_h_<id>`), else null. */
        fun teamOf(name: String) = name.removePrefix("bad_").takeIf { it.startsWith("h_") }?.removePrefix("h_")
        /** Same team content; the folder is set from the Teams list, not the editor, so it doesn't make a version. */
        fun same(a: Team?, b: Team) = a?.copy(folder = b.folder) == b
        /** Every named version, and the newest [HISTORY_UNNAMED_MAX] unnamed ones. */
        fun cap(list: List<TeamVersion>): List<TeamVersion> {
            var drop = list.count { it.label == null } - HISTORY_UNNAMED_MAX
            return if (drop <= 0) list else list.filter { it.label != null || drop-- <= 0 }
        }
    }
}
