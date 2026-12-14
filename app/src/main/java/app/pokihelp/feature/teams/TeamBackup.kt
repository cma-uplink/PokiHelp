package app.pokihelp.feature.teams

import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

const val BACKUP_FORMAT = "pokihelp-teams-backup"
const val BACKUP_VERSION = 1
/** A backup of hundreds of full teams is well under 1 MB; anything bigger isn't ours. */
const val BACKUP_MAX_BYTES = 5 * 1024 * 1024
const val NOTE_MAX_CHARS = 1000
const val TEAM_NAME_MAX_CHARS = 100

const val NOT_A_BACKUP = "This file isn't a PokiHelp teams backup."

private val backupJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** The whole backup file: format tag, version, then every team as the store saves it. */
fun encodeBackup(teams: List<Team>): String = buildJsonObject {
    put("format", BACKUP_FORMAT)
    put("version", BACKUP_VERSION)
    put("teams", JsonArray(teams.map { backupJson.encodeToJsonElement(Team.serializer(), it) }))
}.toString()

sealed interface BackupRead {
    /** [skipped] teams in the file couldn't be read and were left out. */
    data class Ok(val teams: List<Team>, val skipped: Int) : BackupRead
    data class Bad(val message: String) : BackupRead
}

/** Reads a backup file. Never throws: anything that isn't a backup we can read comes back as [BackupRead.Bad] with a plain message. */
fun decodeBackup(text: String): BackupRead {
    if (text.length > BACKUP_MAX_BYTES) return BackupRead.Bad("This file is too big to be a PokiHelp backup.")
    val root = runCatching { backupJson.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return BackupRead.Bad(NOT_A_BACKUP)
    if ((root["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content != BACKUP_FORMAT) return BackupRead.Bad(NOT_A_BACKUP)
    val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: return BackupRead.Bad(NOT_A_BACKUP)
    if (version > BACKUP_VERSION) return BackupRead.Bad("This backup was made by a newer PokiHelp. Update the app, then try again.")
    if (version < 1) return BackupRead.Bad(NOT_A_BACKUP)
    val list = root["teams"] as? JsonArray ?: return BackupRead.Bad(NOT_A_BACKUP)
    val teams = list.mapNotNull { e ->
        runCatching { backupJson.decodeFromJsonElement(Team.serializer(), e) }.getOrNull()?.takeIf { it.id.isNotBlank() }?.let(::normalizeTeam)
    }
    val skipped = list.size - teams.size
    return when {
        teams.isNotEmpty() -> BackupRead.Ok(teams, skipped)
        skipped > 0 -> BackupRead.Bad("None of the teams in this backup could be read.")
        else -> BackupRead.Bad("This backup has no teams in it.")
    }
}

/** The editor expects exactly six slots of four moves; a hand-edited file may not have them. Long text is cut. */
internal fun normalizeTeam(t: Team): Team = t.copy(
    name = t.name.take(TEAM_NAME_MAX_CHARS),
    note = t.note.take(NOTE_MAX_CHARS),
    folder = t.folder?.let(::cleanFolderName),
    slots = List(TEAM_SIZE) { i -> t.slots.getOrNull(i)?.let { s -> s.copy(moves = List(MOVES_PER_SLOT) { s.moves.getOrNull(it) }) } ?: TeamSlot() },
)

/** What a restore did: the new list and the counts for the message. */
data class MergeResult(val teams: List<Team>, val added: Int, val copies: Int, val alreadyHere: Int)

/**
 * Adds [restored] after [existing]; never removes or changes an existing team. New id: added (duplicates the user kept
 * stay duplicates). Same id and same content: skipped. Same id, different content (edited since the backup): added as a
 * copy with a new id and a "copy" name when the name is taken, unless such a copy is already here from an earlier
 * restore (equal apart from id and name), so restoring again adds nothing.
 */
fun mergeRestored(existing: List<Team>, restored: List<Team>, newId: () -> String): MergeResult {
    val out = existing.toMutableList()
    var added = 0; var copies = 0; var already = 0
    for (r in restored) {
        val clash = out.firstOrNull { it.id == r.id }
        when {
            clash == null -> { out += r; added++ }
            clash == r || out.any { it.copy(id = r.id, name = r.name) == r } -> already++
            else -> {
                val names = out.map(Team::name)
                out += r.copy(id = newId(), name = if (r.name in names) copyName(r.name, names) else r.name)
                copies++
            }
        }
    }
    return MergeResult(out, added, copies, already)
}

fun restoreMessage(m: MergeResult, skipped: Int): String {
    val restored = m.added + m.copies
    fun teams(n: Int) = if (n == 1) "1 team" else "$n teams"
    val parts = mutableListOf(if (restored == 0) "Nothing new to restore." else "Restored ${teams(restored)}.")
    if (m.copies > 0) parts += if (m.copies == 1) "1 was added as a copy." else "${m.copies} were added as copies."
    if (m.alreadyHere > 0) parts += if (m.alreadyHere == 1) "1 was already here." else "${m.alreadyHere} were already here."
    if (skipped > 0) parts += "$skipped couldn't be read."
    return parts.joinToString(" ")
}
