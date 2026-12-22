package app.pokihelp.feature.search

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.art.AppIcons
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.core.domain.search
import app.pokihelp.feature.pro.icon
import app.pokihelp.feature.pro.proHubSections
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.ui.Routes

/** A screen Home's search can open. [words] are extra search terms ("speed" finds Stat tiers). */
data class SearchTool(val name: String, val line: String, val route: String, val icon: ImageVector, val words: String = "")

/** Every tool screen that is live in this build: the ones outside the All tools hub, then the hub's own rows. */
fun searchTools(): List<SearchTool> = listOf(
    SearchTool("Teams", "Build and edit your teams", Routes.TEAMS, AppIcons[IconMeaning.Teams], "team builder"),
    SearchTool("Meta", "Usage and tournaments", Routes.META, AppIcons[IconMeaning.Meta], "usage tournaments"),
    SearchTool("Regulation", "Rules and the legal list", Routes.REGULATION, AppIcons[IconMeaning.Regulation], "rules"),
    SearchTool("Settings", "Theme, format and data", Routes.SETTINGS, AppIcons[IconMeaning.Settings], "report problem bug"),
    SearchTool("All tools", "Every tool in one list", Routes.PRO, AppIcons[IconMeaning.AllTools], "pro tools"),
) + proHubSections().flatMap { it.tools }.mapNotNull { t -> t.route?.let { SearchTool(t.title, t.line, it, t.icon, t.words) } }

/** Tools whose name or extra words match [query], best first. */
fun matchTools(query: String, tools: List<SearchTool>, limit: Int = 5): List<SearchTool> =
    normalizeForSearch(query).let { q -> if (q.isEmpty()) emptyList() else rankByName(tools, q, limit) { "${it.name} ${it.words}" } }

/** Saved teams whose name matches [query], best first. */
fun matchTeams(query: String, teams: List<TeamListItem>, limit: Int = 5): List<TeamListItem> =
    normalizeForSearch(query).let { q -> if (q.isEmpty()) emptyList() else rankByName(teams, q, limit) { it.name } }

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
