package app.pokihelp.feature.backup

import app.pokihelp.feature.collection.addedWords
import app.pokihelp.feature.teams.inWords

/** A restore's report as one sentence, so a test checks every count at once. The app shows [restoreRows]. */
fun restoreSentence(r: RestoreReport): String {
    val m = r.teams
    val restored = if (m == null) 0 else m.added + m.copies
    fun teams(n: Int) = if (n == 1) "1 team" else "$n teams"
    val owned = r.owned?.let { addedWords(it.pokemon, it.builds) }
    val x = r.extras
    val parts = mutableListOf<String>()
    if (m != null) parts += if (restored > 0) "Restored ${teams(restored)}." else if (owned == null && !r.ownedFailed && x == app.pokihelp.feature.teams.ExtrasRestored()) "Nothing new to restore." else "No new teams."
    if (m != null && m.copies > 0) parts += if (m.copies == 1) "1 was added as a copy." else "${m.copies} were added as copies."
    if (m != null && m.alreadyHere > 0) parts += if (m.alreadyHere == 1) "1 was already here." else "${m.alreadyHere} were already here."
    if (r.skipped > 0) parts += "${r.skipped} couldn't be read."
    owned?.let { parts += "$it to My Pokémon." }
    if (r.ownedFailed) parts += "My Pokémon couldn't be restored."
    if (x.added.isNotEmpty()) parts += "Added ${inWords(x.added.map { p -> p.count?.let { n -> "$n ${if (n == 1) one(p.many) else p.many}" } ?: p.many })}."
    if (x.noRoom > 0) parts += "No room for ${x.noRoom} more."
    if (x.noTeam > 0) parts += (if (x.noTeam == 1) "1 team version was" else "${x.noTeam} team versions were") + " left out: the team isn't here."
    val failed = listOfNotNull("teams".takeIf { m == null }) + x.failed
    if (failed.isNotEmpty()) parts += "Couldn't restore ${inWords(failed)}."
    return parts.joinToString(" ")
}

private fun one(many: String) = when (many) {
    "matches" -> "match"
    "Don't suggest entries" -> "Don't suggest entry"
    else -> many.removeSuffix("s")
}

fun restoreSentence(o: RestoreOutcome): String = when (o) {
    is RestoreOutcome.Bad -> o.message
    is RestoreOutcome.Done -> restoreSentence(o.report)
}
