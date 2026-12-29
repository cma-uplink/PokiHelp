package app.pokihelp.feature.backup

import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.teams.inWords
import app.pokihelp.feature.teams.PartAdded

/** One line of the "Restored" sheet: what came back, how many ([count]) or that it did ([done]), and a soft [note]. [problem]: it didn't. */
data class RestoreRow(val label: String, val count: Int? = null, val note: String? = null, val done: Boolean = false, val problem: Boolean = false)

/** "Backup from 14 Dec 2026"; files made before the date was kept in them say "Backup restored". */
fun restoreTitle(r: RestoreReport): String = r.savedAt?.let { "Backup from ${dateText(it.toString())}" } ?: "Backup restored"

private fun PartAdded.row() = RestoreRow(many.replaceFirstChar { it.uppercase() }, count, done = count == null)
private fun wereHere(n: Int) = if (n == 1) "1 was here already" else "$n were here already"
private fun copies(n: Int) = if (n == 1) "1 added as a copy" else "$n added as copies"

/** Every part that came back, then every part that didn't, so nothing goes unsaid. */
fun restoreRows(r: RestoreReport): List<RestoreRow> = buildList {
    r.teams?.let { m ->
        val back = m.added + m.copies
        if (back > 0 || m.alreadyHere > 0) add(RestoreRow(
            "Teams", back, listOfNotNull(copies(m.copies).takeIf { m.copies > 0 }, wereHere(m.alreadyHere).takeIf { m.alreadyHere > 0 }).joinToString(" · ").ifEmpty { null },
        ))
    }
    val parts = r.extras.added
    parts.filter { it.many == "matches" }.forEach { add(it.row()) }
    r.owned?.let { o ->
        if (o.pokemon > 0) add(RestoreRow("Pokémon in My Pokémon", o.pokemon))
        if (o.builds > 0) add(RestoreRow("Builds in My Pokémon", o.builds))
    }
    parts.filter { it.many != "matches" }.sortedBy { it.count == null }.forEach { add(it.row()) }
    if (isEmpty()) add(RestoreRow("Nothing new in this backup"))
    if (r.skipped > 0) add(RestoreRow("Could not be read", r.skipped, problem = true))
    if (r.extras.noRoom > 0) add(RestoreRow("No room for", r.extras.noRoom, problem = true))
    if (r.extras.noTeam > 0) add(RestoreRow("Team versions left out", r.extras.noTeam, "The team is not here", problem = true))
    val failed = listOfNotNull("teams".takeIf { r.teams == null }, "My Pokémon".takeIf { r.ownedFailed }) + r.extras.failed
    if (failed.isNotEmpty()) add(RestoreRow("Could not restore ${inWords(failed)}", problem = true))
}
