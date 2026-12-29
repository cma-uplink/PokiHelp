package app.pokihelp.core.notify

/** What a saved team looked like at the last run: its top threats, the ones it cannot answer, and whether they were live data. */
data class TeamThreatMemory(val top: List<String>, val unanswered: Set<String>, val live: Boolean)

/**
 * Threats to announce: ids unanswered now that were not in the previous top list. No previous memory (baseline) or a switch
 * between live and Smogon lists: empty, the caller only stores [now].
 */
fun threatAlerts(prev: TeamThreatMemory?, now: TeamThreatMemory): List<String> {
    if (prev == null || prev.live != now.live) return emptyList()
    val before = prev.top.toSet()
    return now.unanswered.filter { it !in before }
}

/** "No answer to Kingambit" or "No answer to Kingambit and 2 others", under the team's name. */
fun threatText(names: List<String>): String {
    val rest = names.size - 1
    val tail = when { rest <= 0 -> ""; rest == 1 -> " and 1 other"; else -> " and $rest others" }
    return "No answer to ${names.first()}$tail"
}
