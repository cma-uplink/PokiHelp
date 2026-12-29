package app.pokihelp.feature.teams

import app.pokihelp.core.data.Team

/*
 * Folders live on the teams: a folder exists while a team is in it, so there is no folder list to keep in step.
 * Creating one is moving a team into a new name; deleting one takes its teams out of it and never deletes a team.
 */

const val FOLDER_NAME_MAX_CHARS = 40

/** Trimmed and cut to [FOLDER_NAME_MAX_CHARS]; null (no folder) when blank. */
fun cleanFolderName(name: String): String? = name.trim().take(FOLDER_NAME_MAX_CHARS).trim().ifEmpty { null }

/** The folders in use, A to Z ignoring case, with how many teams each holds. */
fun folderCounts(folders: List<String?>): Map<String, Int> =
    folders.filterNotNull().groupingBy { it }.eachCount().toSortedMap(String.CASE_INSENSITIVE_ORDER.then(naturalOrder()))

fun teamMovedTo(team: Team, id: String, folder: String?): Team = if (team.id == id) team.copy(folder = folder) else team

/** Undo for a move into [to]: back to [from], unless the team was moved again since. */
fun moveUndone(team: Team, id: String, from: String?, to: String?): Team = if (team.id == id && team.folder == to) team.copy(folder = from) else team

/** What a move says: "Moved Rain Balance to Testing", or out of its folder. */
fun movedWords(team: String, from: String?, to: String?): String = if (to != null) "Moved $team to $to" else "Took $team out of ${from ?: "its folder"}"

/** Renaming onto a name already in use merges the two folders. */
fun folderRenamed(team: Team, from: String, to: String?): Team = if (team.folder == from) team.copy(folder = to) else team
