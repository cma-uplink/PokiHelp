package app.pokihelp.feature.teams

import app.pokihelp.core.data.Team

/*
 * Folders live on the teams: a folder exists while a team is in it, so there is no folder list to keep in step.
 * Creating one is moving a team into a new name; deleting one moves its teams to "No folder" and never deletes a team.
 */

const val FOLDER_NAME_MAX_CHARS = 40

/** Trimmed and cut to [FOLDER_NAME_MAX_CHARS]; null (No folder) when blank. */
fun cleanFolderName(name: String): String? = name.trim().take(FOLDER_NAME_MAX_CHARS).trim().ifEmpty { null }

/** Folder names in use, A to Z ignoring case. */
fun folderNames(teams: List<Team>): List<String> =
    teams.mapNotNull { it.folder }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER.then(naturalOrder()))

/** One list section: [folder] null is "No folder". */
data class TeamGroup<T>(val folder: String?, val items: List<T>)

/** Named folders A to Z, then No folder; each keeps the list's own order. Empty groups are left out. */
fun <T> groupByFolder(items: List<T>, folderOf: (T) -> String?): List<TeamGroup<T>> {
    val byFolder = items.groupBy(folderOf)
    val named = byFolder.keys.filterNotNull().sortedWith(String.CASE_INSENSITIVE_ORDER.then(naturalOrder()))
    return (named + listOf(null)).mapNotNull { f -> byFolder[f]?.let { TeamGroup(f, it) } }
}

fun teamMovedTo(team: Team, id: String, folder: String?): Team = if (team.id == id) team.copy(folder = folder) else team

/** Renaming onto a name already in use merges the two folders. */
fun folderRenamed(team: Team, from: String, to: String?): Team = if (team.folder == from) team.copy(folder = to) else team
