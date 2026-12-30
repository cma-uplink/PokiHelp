package app.pokihelp.feature.search

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.EMPTY_SLOT_NAME
import app.pokihelp.core.domain.SearchQuery
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.core.domain.search
import app.pokihelp.feature.pro.meaning
import app.pokihelp.feature.pro.proHubSections
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.ui.Routes

/** A screen Home's search can open. [words] are extra search terms ("speed" finds Stat tiers). */
data class SearchTool(val name: String, val line: String, val route: String, val icon: IconMeaning, val words: String = "")

/** Every tool screen that is live in this build: the ones outside the All tools hub, then the hub's own rows. */
fun searchTools(): List<SearchTool> = listOf(
    SearchTool("Teams", "Build and edit your teams", Routes.TEAMS, IconMeaning.Teams, "team builder"),
    SearchTool("Meta", "Usage and tournaments", Routes.META, IconMeaning.Meta, "usage tournaments"),
    SearchTool("Regulation", "Rules and the legal list", Routes.REGULATION, IconMeaning.Regulation, "rules"),
    SearchTool("Settings", "Theme, format and data", Routes.SETTINGS, IconMeaning.Settings, "report problem bug"),
    SearchTool("All tools", "Every tool in one list", Routes.PRO, IconMeaning.AllTools, "pro tools"),
) + proHubSections().flatMap { it.tools }.map { t -> SearchTool(t.title, t.line, t.route, t.meaning, t.words) } + listOf(
    // Parts of a bigger tool: no tile of their own, still found by name.
    SearchTool("Vs the meta", "Test a set against the top 20", Routes.massCalc(), IconMeaning.VsMeta),
    SearchTool("KO odds", "Hits over two turns", Routes.KO_ODDS, IconMeaning.KoOdds),
    SearchTool("Season goals", "How far you are", Routes.SEASONS, IconMeaning.Seasons),
)

/** Tools whose name or extra words match [query], best first. */
fun matchTools(query: String, tools: List<SearchTool>, limit: Int = SEARCH_GROUP_LIMIT): List<SearchTool> =
    if (normalizeForSearch(query).isEmpty()) emptyList() else rankByName(tools, query, limit) { "${it.name} ${it.words}" }

/** A saved team found by its name, or ([has]) by the name of a Pokémon on it. */
data class FoundTeam(val team: TeamListItem, val has: String? = null)

/** Saved teams whose name matches [query], best first, then the ones with a Pokémon it names. A typo finds a team name only. */
fun matchTeams(query: String, teams: List<TeamListItem>, limit: Int = SEARCH_GROUP_LIMIT): List<FoundTeam> {
    if (normalizeForSearch(query).isEmpty()) return emptyList()
    val byName = rankByName(teams, query, limit) { it.name }
    val q = SearchQuery.of(query)
    val byMember = teams.filter { it !in byName }.mapNotNull { t ->
        t.members.filter { it.name != EMPTY_SLOT_NAME }.mapNotNull { m -> q.rank(m.name)?.takeIf(::isDirect)?.let { it to m.name } }.minByOrNull { it.first }?.let { it.first to FoundTeam(t, it.second) }
    }.sortedBy { it.first }.map { it.second }
    return (byName.map { FoundTeam(it) } + byMember).take(limit)
}

/** The search that lists the Pokémon that can have [ability] (the Dex's "Has an ability" filter). */
fun abilityQuery(ability: Ability): String = "ability:${ability.id}"

/**
 * An ability typed in full ("intimidate") among [abilities] (the search's ability results) and how many Dex Pokémon can have it,
 * so search can offer those Pokémon. Null for half a name or an ability no Pokémon has.
 */
fun abilityShortcut(query: String, abilities: List<Ability>, data: GameData): Pair<Ability, Int>? {
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return null
    val ability = abilities.firstOrNull { normalizeForSearch(it.name) == q } ?: return null
    return search(abilityQuery(ability), data).speciesTotal.takeIf { it > 0 }?.let { ability to it }
}
