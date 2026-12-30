package app.pokihelp.core.notify

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate

/** What the background job remembers between runs so nothing is announced twice. */
data class NotifyState(
    val lastNotifiedUpdate: Int? = null, val lastRegulation: String? = null,
    val weeklySentWeek: String? = null, val watchSent: Map<String, String> = emptyMap(), // "id:up|down" -> yyyy-MM-dd
    val teams: Map<String, TeamThreatMemory> = emptyMap(),
    val codes: Set<String>? = null, // every gift code seen so far; null before the first run
) {
    /** Drops the memory of teams that are no longer saved. */
    fun pruneTeams(existing: Set<String>): NotifyState = copy(teams = teams.filterKeys { it in existing })
}

/**
 * What [kind] remembers is forgotten, so the next run after its switch goes on is a silent baseline. The update alert keeps its
 * memory: an update that is out is news the first time, and it is announced once per version either way.
 */
fun NotifyState.without(kind: NotifyKind): NotifyState = when (kind) {
    NotifyKind.UPDATE -> this
    NotifyKind.REGULATION -> copy(lastRegulation = null)
    NotifyKind.WATCHLIST -> copy(weeklySentWeek = null, watchSent = emptyMap())
    NotifyKind.TEAMS -> copy(teams = emptyMap())
    NotifyKind.CODES -> copy(codes = null)
}

private const val SEP = '\t'
private const val LIST = ','

/** One tab-separated line per fact. Ids never hold a tab or comma, so lines holding one are dropped on read. */
fun formatNotifyState(s: NotifyState): String = buildList {
    s.lastNotifiedUpdate?.let { add("update$SEP$it") }
    s.lastRegulation?.let { add("regulation$SEP$it") }
    s.codes?.let { add("codes$SEP${it.sorted().joinToString("$LIST")}") }
    s.weeklySentWeek?.let { add("week$SEP$it") }
    s.watchSent.toSortedMap().forEach { (k, d) -> add("watch$SEP$k$SEP$d") }
    s.teams.toSortedMap().forEach { (id, m) -> add("team$SEP$id$SEP${if (m.live) 1 else 0}$SEP${m.top.joinToString("$LIST")}$SEP${m.unanswered.joinToString("$LIST")}") }
}.joinToString("\n")

/** Tolerant: a garbled line is skipped, garbage as a whole gives an empty state, and it never throws. */
fun parseNotifyState(text: String?): NotifyState {
    var state = NotifyState()
    val watch = mutableMapOf<String, String>()
    val teams = mutableMapOf<String, TeamThreatMemory>()
    for (line in text.orEmpty().lines()) runCatching {
        val f = line.split(SEP)
        when (f[0]) {
            "update" -> if (f.size == 2) f[1].toIntOrNull()?.let { state = state.copy(lastNotifiedUpdate = it) }
            "regulation" -> if (f.size == 2 && f[1].isNotBlank()) state = state.copy(lastRegulation = f[1])
            "codes" -> if (f.size == 2) state = state.copy(codes = f[1].split(LIST).filter { it.isNotBlank() }.toSet())
            "week" -> if (f.size == 2 && f[1].matches(Regex("\\d{4}-W\\d{2}"))) state = state.copy(weeklySentWeek = f[1])
            "watch" -> if (f.size == 3 && f[1].isNotBlank() && runCatching { LocalDate.parse(f[2]) }.isSuccess) watch[f[1]] = f[2]
            "team" -> if (f.size == 5 && f[1].isNotBlank() && f[2] in setOf("0", "1"))
                teams[f[1]] = TeamThreatMemory(f[3].split(LIST).filter { it.isNotBlank() }, f[4].split(LIST).filter { it.isNotBlank() }.toCollection(LinkedHashSet()), f[2] == "1")
        }
    }
    return state.copy(watchSent = watch, teams = teams)
}

/** [NotifyState] as a file in [dir] (no-backup storage), written through a temp file and an atomic move. */
class NotifyStateStore(private val dir: File) {
    private val mutex = Mutex()
    private val file get() = File(dir, "state.txt")

    suspend fun read(): NotifyState = mutex.withLock { withContext(Dispatchers.IO) { parseNotifyState(runCatching { file.readText() }.getOrNull()) } }

    suspend fun write(s: NotifyState) = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                dir.mkdirs()
                val tmp = File(dir, "state.txt.tmp")
                tmp.writeText(formatNotifyState(s))
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            }
        }
        Unit
    }
}
