package app.pokihelp.core.data

import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.home.TeamGlance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * The last thing worked out for each team, kept in [file] so it shows at once after the app was closed. It holds one [T] per team and
 * format, and hands it out only while the team's sets are the ones it was worked out for. The usage data may have moved on since, so a
 * screen shows it until the new answer is there and never instead of working that out. It is a cache: an unreadable file counts as
 * empty, and a failed write is ignored. [get] reads the file the first time, so call it off the main thread.
 */
class SavedResults<T : Any>(private val file: File, serializer: KSerializer<T>, private val scope: CoroutineScope, private val writeDelayMs: Long = 1_000) {
    @Serializable
    internal data class Entry<T>(val key: String, val sets: String, val value: T)

    private val format = ListSerializer(Entry.serializer(serializer))
    private val writing = Mutex()
    private var queued = false // guarded by this

    private val entries: LinkedHashMap<String, Entry<T>> by lazy {
        val read = runCatching { json.decodeFromString(format, file.readText()) }.getOrDefault(emptyList())
        LinkedHashMap<String, Entry<T>>().apply { read.forEach { put(it.key, it) } }
    }

    fun get(teamId: String, slots: List<TeamSlot>, doubles: Boolean): T? {
        val sets = setsKey(slots)
        return synchronized(this) { entries[key(teamId, doubles)] }?.takeIf { it.sets == sets }?.value
    }

    fun put(teamId: String, slots: List<TeamSlot>, doubles: Boolean, value: T) {
        val e = Entry(key(teamId, doubles), setsKey(slots), value)
        val write = synchronized(this) {
            if (entries[e.key] == e) return
            entries.remove(e.key) // so the newest stands last and the oldest goes first
            entries[e.key] = e
            while (entries.size > MAX_TEAMS) entries.remove(entries.keys.first())
            !queued.also { queued = true }
        }
        // A slider drag gives many answers; they are one write.
        if (write) scope.launch(Dispatchers.IO) { delay(writeDelayMs); save() }
    }

    private suspend fun save() = writing.withLock {
        val now = synchronized(this) { queued = false; entries.values.toList() }
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.writeText(json.encodeToString(format, now))
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
        Unit
    }

    private fun key(teamId: String, doubles: Boolean) = "$teamId ${if (doubles) "doubles" else "singles"}"

    internal companion object {
        const val MAX_TEAMS = 60
        private val json = Json { ignoreUnknownKeys = true }

        /** Everything a score reads of a team's sets; the shiny mark and the locks change none. */
        internal fun setsKey(slots: List<TeamSlot>): String {
            val text = json.encodeToString(slots.map { it.copy(shiny = false, keep = emptySet(), locks = SlotLocks.NONE) })
            return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }
}

/** [scores]: the grade the Teams list and the team page show. [glances]: Home's card, which also names weak spots and foes. */
class SavedTeamResults(val scores: SavedResults<TeamScore>, val glances: SavedResults<TeamGlance>) {
    constructor(dir: File, scope: CoroutineScope) : this(
        SavedResults(File(dir, "scores.json"), TeamScore.serializer(), scope), SavedResults(File(dir, "home.json"), TeamGlance.serializer(), scope),
    )
}
