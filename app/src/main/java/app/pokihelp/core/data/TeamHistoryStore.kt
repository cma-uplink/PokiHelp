package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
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

/** Versions oldest first. [error]: the history couldn't be read (nothing is lost: the team itself is in the teams store). */
data class HistoryState(val versions: List<TeamVersion>, val error: Boolean = false)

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
) : TeamHistoryRecorder {
    /** The app's store; lets AppContainer wire it in one line. */
    constructor(context: Context, teams: Flow<TeamsState>, scope: CoroutineScope) : this(context.teamHistoryDataStore, teams, scope)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val waiting = HashMap<String, Job>() // debounced edits by team id; guarded by itself

    init {
        // Orphans: history of teams that no longer exist. Skipped when any team couldn't be read: its id is unknown.
        scope.launch {
            val s = try { teams.first() } catch (e: CancellationException) { throw e } catch (e: Exception) { return@launch }
            if (s.error || s.unreadable > 0) return@launch
            val ids = s.teams.mapTo(HashSet()) { it.id }
            write { p -> p.asMap().keys.filter { k -> teamOf(k.name)?.let { it !in ids } == true }.forEach { p.remove(it) } }
        }
    }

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

    /** Every stored version of [teamIds] for a backup; teams without any are left out. Null when the history can't be read. */
    suspend fun all(teamIds: List<String>): Map<String, List<TeamVersion>>? = try {
        val p = store.data.first()
        teamIds.associateWith { decode(p[key(it)]).orEmpty() }.filterValues { it.isNotEmpty() }
    } catch (e: IOException) {
        null
    }

    /** Adds the versions of a backup that aren't here, by time, under the usual cap. How many, or null when they couldn't be saved. */
    suspend fun merge(teamId: String, restored: List<TeamVersion>): Int? {
        var n = 0
        val ok = change(teamId) { list ->
            val new = restored.filter { r -> list.none { it.id == r.id } }.distinctBy { it.id }
            n = new.size
            (list + new).sortedBy { it.at }
        }
        return n.takeIf { ok }
    }

    private fun version(team: Team, kind: String) = TeamVersion(newId(), clock(), team, kind = kind)

    /** Read-change-write of one team's list in one edit. False when it couldn't be saved. */
    private suspend fun change(teamId: String, f: (List<TeamVersion>) -> List<TeamVersion>): Boolean = write { p ->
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
        store.editFully(block)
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
