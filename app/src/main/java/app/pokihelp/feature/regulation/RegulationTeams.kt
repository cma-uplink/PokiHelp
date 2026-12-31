package app.pokihelp.feature.regulation

import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A saved team under a regulation: [out] names its Pokémon and items that are not allowed; empty = the team is fine. */
data class TeamUnder(val id: String, val name: String, val out: List<String>)

/**
 * [teams] with at least one Pokémon, judged by [reg]'s own lists. Only an id some regulation of [file] lists can be out: the lists leave out
 * battle-only and cosmetic forms, so an id none of them knows says nothing.
 */
fun teamsUnder(teams: List<Team>, reg: Regulation, file: RegulationFile, nameOf: (String) -> String): List<TeamUnder> {
    val known = file.regulations.flatMapTo(HashSet()) { it.legal.species + it.legal.items }
    val legal = (reg.legal.species + reg.legal.items).toHashSet()
    return teams.filter { t -> t.slots.any { it.speciesId != null } }.map { t ->
        val used = t.slots.mapNotNull { it.speciesId } + t.slots.filter { it.speciesId != null }.mapNotNull { it.item }
        TeamUnder(t.id, t.name, used.distinct().filter { it in known && it !in legal }.map(nameOf))
    }
}

/** "All 3 of your teams are legal.", "Your team is legal.", "Rain needs a change: Incineroar.", "2 of your 5 teams need a change."; null without teams. */
fun teamsUnderText(teams: List<TeamUnder>): String? {
    val changed = teams.filter { it.out.isNotEmpty() }
    return when {
        teams.isEmpty() -> null
        changed.isEmpty() -> if (teams.size == 1) "Your team is legal." else "All ${teams.size} of your teams are legal."
        changed.size == 1 -> changed[0].let { "${it.name} needs a change: ${it.out.joinToString()}." }
        else -> "${changed.size} of your ${teams.size} teams need a change."
    }
}

/** How long Home speaks of a regulation that just started. */
const val REGULATION_NEWS_DAYS = 14L

/** Home's line on a regulation that started less than [REGULATION_NEWS_DAYS] days ago. */
data class RegulationNews(val id: String, val title: String, val text: String)

/** Null when the current regulation is the one last [seen], is older, or has no start date. */
fun regulationNews(file: RegulationFile, seen: String?, teams: List<Team>, today: LocalDate, nameOf: (String) -> String): RegulationNews? {
    val reg = currentRegulation(file, today)?.takeIf { it.id != seen } ?: return null
    val start = reg.start?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    if (ChronoUnit.DAYS.between(start, today) >= REGULATION_NEWS_DAYS) return null
    val added = reg.added?.species?.size ?: 0
    val removed = reg.removed?.species?.size ?: 0
    val changes = listOfNotNull("$added new Pokémon".takeIf { added > 0 }, "$removed removed".takeIf { removed > 0 }).joinToString(", ").ifEmpty { null }?.let { "$it." }
    return RegulationNews(reg.id, "${regulationName(reg.name)} has started", listOfNotNull(changes, teamsUnderText(teamsUnder(teams, reg, file, nameOf))).joinToString(" ").ifEmpty { "See its rules." })
}
