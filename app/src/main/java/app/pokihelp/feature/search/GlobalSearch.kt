package app.pokihelp.feature.search

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.pro.ANY_PRO_READY
import app.pokihelp.feature.pro.icon
import app.pokihelp.feature.pro.proHubSections
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY
import app.pokihelp.ui.Routes

/** A screen Home's search can open. [words] are extra search terms ("speed" finds Stat tiers). */
data class SearchTool(val name: String, val line: String, val route: String, val icon: ImageVector, val words: String = "")

/** Every tool screen that is live in this build; pro tools follow their flags. */
fun searchTools(): List<SearchTool> = listOfNotNull(
    SearchTool("Damage calc", "Damage and KO chances", Routes.CALC, VoxelIcons.calc, "calculator"),
    SearchTool("Stat tiers", "Who outspeeds whom", Routes.SPEED, VoxelIcons.tiers, "speed tiers"),
    SearchTool("Teams", "Build and edit your teams", Routes.TEAMS, VoxelIcons.teams, "team builder"),
    SearchTool("Type chart", "Type matchups", Routes.TYPE_CHART, VoxelIcons.types, "weakness effectiveness"),
    SearchTool("Counters", "Who beats a Pokémon", Routes.counters(), VoxelIcons.shield, "checks threats"),
    SearchTool("Meta", "Usage and tournaments", Routes.META, VoxelIcons.meta, "usage tournaments"),
    SearchTool("Regulation", "Rules and the legal list", Routes.REGULATION, VoxelIcons.regulation, "rules"),
    SearchTool("Settings", "Theme, format and data", Routes.SETTINGS, VoxelIcons.settings, "report problem bug"),
    if (COLLECTION_READY) SearchTool("My Pokémon", "The Pokémon you own", Routes.COLLECTION, VoxelIcons.dex, "collection owned") else null,
    if (WEAKNESS_READY) SearchTool("Find by matchup", "Pokémon that resist or hit types", Routes.matchFinder(emptyList()), VoxelIcons.types, "resist") else null,
    if (ANY_PRO_READY) SearchTool("Pro tools", "Battle, prep and ranked tools", Routes.PRO, VoxelIcons.calc) else null,
) + proHubSections().flatMap { it.tools }.mapNotNull { t -> t.route?.let { SearchTool(t.title, t.line, it, t.icon) } }

/** Tools whose name or extra words match [query], best first. */
fun matchTools(query: String, tools: List<SearchTool>, limit: Int = 5): List<SearchTool> =
    normalizeForSearch(query).let { q -> if (q.isEmpty()) emptyList() else rankByName(tools, q, limit) { "${it.name} ${it.words}" } }

/** Saved teams whose name matches [query], best first. */
fun matchTeams(query: String, teams: List<TeamListItem>, limit: Int = 5): List<TeamListItem> =
    normalizeForSearch(query).let { q -> if (q.isEmpty()) emptyList() else rankByName(teams, q, limit) { it.name } }
