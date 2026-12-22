package app.pokihelp.feature.teams

import app.pokihelp.AppIdentity
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.collection.BUILD_LABEL_MAX
import app.pokihelp.feature.collection.OwnedAdded
import app.pokihelp.feature.collection.addedWords
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

const val BACKUP_FORMAT = "pokihelp-teams-backup"
const val BACKUP_VERSION = 1
/** A full, real backup is about 12 MB (measured in BackupExtrasTest): room for that and some growth. */
const val BACKUP_MAX_BYTES = 16 * 1024 * 1024
const val BACKUP_MAX_TEAMS = 10_000
const val NOTE_MAX_CHARS = 1000
const val TEAM_NAME_MAX_CHARS = 100

const val TOO_MUCH = "This file has more in it than a ${AppIdentity.APP_NAME} backup can, so nothing was restored."
const val NOT_A_BACKUP = "This file isn't a ${AppIdentity.APP_NAME} teams backup."

private val backupJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/**
 * The whole backup file: format tag, version, then every team as the store saves it, and My Pokémon under "owned" (spec 6.1:
 * the version stays 1; older apps ignore the key).
 */
fun encodeBackup(teams: List<Team>, owned: List<OwnedEntry> = emptyList(), extras: BackupExtras = BackupExtras()): String = buildJsonObject {
    put("format", BACKUP_FORMAT)
    put("version", BACKUP_VERSION)
    put("teams", JsonArray(teams.map { backupJson.encodeToJsonElement(Team.serializer(), it) }))
    if (owned.isNotEmpty()) put("owned", JsonArray(owned.map { backupJson.encodeToJsonElement(OwnedEntry.serializer(), it) }))
    encodeExtras(extras).forEach { (key, part) -> put(key, part) }
}.toString()

sealed interface BackupRead {
    /** [skipped] entries in the file couldn't be read and were left out. [owned]: My Pokémon in the file. */
    data class Ok(val teams: List<Team>, val skipped: Int, val owned: List<OwnedEntry> = emptyList(), val extras: BackupExtras = BackupExtras()) : BackupRead
    data class Bad(val message: String) : BackupRead
}

/** Reads a backup file. Never throws: anything that isn't a backup we can read comes back as [BackupRead.Bad] with a plain message. */
fun decodeBackup(text: String): BackupRead {
    if (text.length > BACKUP_MAX_BYTES) return BackupRead.Bad("This file is too big to be a ${AppIdentity.APP_NAME} backup.")
    val root = runCatching { backupJson.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return BackupRead.Bad(NOT_A_BACKUP)
    if ((root["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content != BACKUP_FORMAT) return BackupRead.Bad(NOT_A_BACKUP)
    val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: return BackupRead.Bad(NOT_A_BACKUP)
    if (version > BACKUP_VERSION) return BackupRead.Bad("This backup was made by a newer ${AppIdentity.APP_NAME}. Update the app, then try again.")
    if (version < 1) return BackupRead.Bad(NOT_A_BACKUP)
    if (hasTooMuch(root)) return BackupRead.Bad(TOO_MUCH)
    val list = root["teams"] as? JsonArray ?: return BackupRead.Bad(NOT_A_BACKUP)
    val teams = list.mapNotNull { e ->
        runCatching { backupJson.decodeFromJsonElement(Team.serializer(), e) }.getOrNull()?.takeIf { it.id.isNotBlank() }?.let(::normalizeTeam)
    }
    val ownedRaw = (root["owned"] as? JsonArray).orEmpty()
    val ownedRead = ownedRaw.mapNotNull { e ->
        runCatching { backupJson.decodeFromJsonElement(OwnedEntry.serializer(), e) }.getOrNull()?.takeIf { it.speciesId.isNotBlank() }?.let(::normalizeOwned)
    }
    val owned = ownedRead.distinctBy { it.speciesId }
    val more = decodeExtras(root)
    val extras = more.extras
    val skipped = list.size - teams.size + (ownedRaw.size - ownedRead.size) + more.skipped
    return when {
        // A backup without teams restores too; older apps reject it safely ("no teams in it").
        teams.isNotEmpty() || owned.isNotEmpty() || !extras.isEmpty -> BackupRead.Ok(teams, skipped, owned, extras)
        skipped > 0 -> BackupRead.Bad("Nothing in this backup could be read.")
        else -> BackupRead.Bad("This backup is empty.")
    }
}

/** Kept move places outside 0-3 in a hand-edited file are dropped. */
private fun cleanKeep(keep: Set<Int>): Set<Int> = keep.filterTo(HashSet()) { it in 0 until MOVES_PER_SLOT }

/** The editor expects exactly six slots of four moves; a hand-edited file may not have them. Long text is cut. */
internal fun normalizeTeam(t: Team): Team = t.copy(
    name = t.name.take(TEAM_NAME_MAX_CHARS),
    note = t.note.take(NOTE_MAX_CHARS),
    folder = t.folder?.let(::cleanFolderName),
    slots = List(TEAM_SIZE) { i -> t.slots.getOrNull(i)?.let { s -> s.copy(moves = List(MOVES_PER_SLOT) { s.moves.getOrNull(it) }, keep = cleanKeep(s.keep)) } ?: TeamSlot() },
)

/** A hand-edited file may hold builds of another species, short move lists or long names: fix or drop them. */
internal fun normalizeOwned(e: OwnedEntry): OwnedEntry = e.copy(
    builds = e.builds.filter { it.id.isNotBlank() && it.slot.speciesId == e.speciesId }.distinctBy { it.id }.map { b ->
        b.copy(label = b.label.take(BUILD_LABEL_MAX), slot = b.slot.copy(moves = List(MOVES_PER_SLOT) { b.slot.moves.getOrNull(it) }, keep = cleanKeep(b.slot.keep)))
    },
)

/** What a restore did: the new list and the counts for the message. */
/** [ids]: each restored team's id in the backup -> the id of the team it is on the phone (a new one for a copy). */
data class MergeResult(val teams: List<Team>, val added: Int, val copies: Int, val alreadyHere: Int, val ids: Map<String, String> = emptyMap())

/**
 * Adds [restored] after [existing]; never removes or changes an existing team. New id: added (duplicates the user kept
 * stay duplicates). Same id and same content: skipped. Same id, different content (edited since the backup): added as a
 * copy with a new id and a "copy" name when the name is taken, unless such a copy is already here from an earlier
 * restore (equal apart from id and name), so restoring again adds nothing.
 */
fun mergeRestored(existing: List<Team>, restored: List<Team>, newId: () -> String): MergeResult {
    val out = existing.toMutableList()
    var added = 0; var copies = 0; var already = 0
    val ids = HashMap<String, String>()
    for (r in restored) {
        val clash = out.firstOrNull { it.id == r.id }
        val same = if (clash == r) clash else out.firstOrNull { it.copy(id = r.id, name = r.name) == r }
        when {
            clash == null -> { out += r; added++; ids[r.id] = r.id }
            same != null -> { already++; ids[r.id] = same.id }
            else -> {
                val names = out.map(Team::name)
                val id = newId()
                out += r.copy(id = id, name = if (r.name in names) copyName(r.name, names) else r.name)
                copies++
                ids[r.id] = id
            }
        }
    }
    return MergeResult(out, added, copies, already, ids)
}

/** [m]: null when the teams couldn't be saved. [owned]: what the restore added to My Pokémon, or null when the file had none or they couldn't be saved. */
fun restoreMessage(m: MergeResult?, skipped: Int, owned: OwnedAdded? = null, ownedFailed: Boolean = false, extras: ExtrasRestored = ExtrasRestored()): String {
    val restored = if (m == null) 0 else m.added + m.copies
    fun teams(n: Int) = if (n == 1) "1 team" else "$n teams"
    val ownedWords = owned?.let { addedWords(it.pokemon, it.builds) }
    val parts = mutableListOf<String>()
    if (m != null) parts += (if (restored > 0) "Restored ${teams(restored)}." else if (ownedWords == null && !ownedFailed && extras == ExtrasRestored()) "Nothing new to restore." else "No new teams.")
    if (m != null && m.copies > 0) parts += if (m.copies == 1) "1 was added as a copy." else "${m.copies} were added as copies."
    if (m != null && m.alreadyHere > 0) parts += if (m.alreadyHere == 1) "1 was already here." else "${m.alreadyHere} were already here."
    if (skipped > 0) parts += "$skipped couldn't be read."
    ownedWords?.let { parts += "$it to My Pokémon." }
    if (ownedFailed) parts += "My Pokémon couldn't be restored."
    if (extras.added.isNotEmpty()) parts += "Added ${inWords(extras.added)}."
    if (extras.noRoom > 0) parts += "No room for ${extras.noRoom} more."
    if (extras.noTeam > 0) parts += (if (extras.noTeam == 1) "1 team version was" else "${extras.noTeam} team versions were") + " left out: the team isn't here."
    val failed = listOfNotNull("teams".takeIf { m == null }) + extras.failed
    if (failed.isNotEmpty()) parts += "Couldn't restore ${inWords(failed)}."
    return parts.joinToString(" ")
}

/** "a", "a and b", "a, b and c". */
internal fun inWords(list: List<String>): String = if (list.size < 2) list.joinToString() else list.dropLast(1).joinToString() + " and " + list.last()
