package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import kotlinx.serialization.Serializable

/** One option and its share of this Pokémon's teams, 0..1. [id] "" = no item. */
@Serializable data class Share(val id: String, val p: Double)

/** [spread] is Smogon's "Adamant:2/32/0/0/0/32" (nature, then SP HP/Atk/Def/SpA/SpD/Spe). */
@Serializable data class SpreadShare(val spread: String, val p: Double)

/** Live ladder SP spreads, which the API lists apart from natures: [sp] is HP/Atk/Def/SpA/SpD/Spe. */
@Serializable data class SpShare(val sp: List<Int>, val p: Double)

@Serializable
data class UsageMon(
    val id: String,                    // champions.json species id; Megas are their own entries
    val rank: Int,                     // 1 = most used, in this format
    val usage: Double,                 // share of teams, 0..1
    val prevUsage: Double? = null,     // last month, same family; null = not in last month's data
    val prevRank: Int? = null,
    val lead: Double? = null,          // share of leads, 0..1
    val base: String? = null,          // Mega entries: the team species id ("charizard")
    val trend: List<Double?> = emptyList(), // usage per UsageFormat.months, oldest first; null = absent that month
    val abilities: List<Share>,
    val items: List<Share>,            // top 8; Mega entries hold the stone
    val moves: List<Share>,            // top 12; shares sum to about 4
    val spreads: List<SpreadShare>,    // top 8
    val teammates: List<Share>,        // top 10, species ids
    val otherItems: Double = 0.0,      // share not in [items]
    val otherSpreads: Double = 0.0,    // share not in [spreads]
    // Live ladder only, held apart because the API never pairs them: natures alone (ids "jolly") and SP spreads alone.
    val natures: List<Share> = emptyList(),
    val statPoints: List<SpShare> = emptyList(),
    // Live ladder only: teammates most paired first, with no share (the API gives none, so none is made up). Ranks only.
    val teammateRanks: List<String> = emptyList(),
)

/** An item, ability or move across the whole format. [pct] is the share of all Pokémon on teams that run it, 0..1 (moves sum to about 4). */
@Serializable data class OverallShare(val id: String, val pct: Double)

@Serializable
data class UsageFormat(
    val format: String,        // "gen9championsvgc2026regmc"
    val regulation: String,    // "Reg M-C"
    val month: String,         // "2026-11"
    val cutoff: Int,           // 1630
    val battles: Long,
    val months: List<String>,  // trend months, oldest first, newest == month
    val regChanges: List<String> = emptyList(), // months whose regulation differs from the month before
    val pokemon: List<UsageMon>,
    // Most used first, from the full stats (Pokémon under the list's cut included). Empty in files from before Release K.
    val itemUsage: List<OverallShare> = emptyList(), // "no item" is left out
    val abilityUsage: List<OverallShare> = emptyList(),
    val moveUsage: List<OverallShare> = emptyList(),
    // Ranks only (live ladder data): UsageMon.usage is 0.0 because the source has no usage share, so screens show rank, not %.
    val rankOnly: Boolean = false,
)

@Serializable
data class UsageFile(
    val schema: Int,           // 1
    val version: Long,         // pipeline nextDataVersion; newer wins
    val generatedAt: String,
    val label: String,         // "Sample" (fixture) or "Smogon"
    val source: String,        // "Smogon / Pokémon Showdown usage stats"
    val sourceUrl: String,     // "https://www.smogon.com/stats/2026-11/"
    val doubles: UsageFormat? = null,
    val singles: UsageFormat? = null,
)

@Serializable
data class TourTeam(val placing: Int, val wins: Int, val losses: Int, val ties: Int, val slots: List<TeamSlot>, val spGuessed: Boolean = true)

@Serializable
data class Tournament(
    val id: String, val name: String, val date: String /* yyyy-MM-dd */, val players: Int,
    val url: String,           // "https://play.limitlesstcg.com/tournament/<id>/standings"
    val regulation: String,    // "Reg M-D"
    val bestOf: Int,           // 1 or 3, from the last phase
    val teams: List<TourTeam>, // top 8 that validated, by placing
)

@Serializable
data class TournamentFile(
    val schema: Int, val version: Long, val generatedAt: String,
    val label: String,         // "Sample" or "Limitless"
    val source: String,        // "Limitless tournament results"
    val sourceUrl: String,     // "https://play.limitlesstcg.com/tournaments/completed?game=VGC"
    val regulation: String,
    val tournaments: List<Tournament>, // newest first
)

const val META_SCHEMA = 1
const val SAMPLE_LABEL = "Sample"

/** Hosts a downloaded file may link to (and their subdomains). */
private val LINK_HOSTS = listOf("smogon.com", "limitlesstcg.com", "pokemonshowdown.com", "championsbattledata.com")

/** [url] when it is https on an allowed host; null otherwise (a bad or hijacked file must not open intent: or phishing links). */
fun safeLink(url: String?): String? {
    val u = runCatching { java.net.URI(url ?: return null) }.getOrNull() ?: return null
    val host = u.host?.lowercase() ?: return null
    val ok = u.scheme.equals("https", ignoreCase = true) && u.userInfo == null && (u.port == -1 || u.port == 443) &&
        LINK_HOSTS.any { host == it || host.endsWith(".$it") }
    return url.takeIf { ok }
}

/** Parsed with unsafe links dropped (""), so screens never get a link they shouldn't open. */
fun parseUsageFile(text: String): UsageFile = GameJson.decodeFromString(UsageFile.serializer(), text).let { it.copy(sourceUrl = safeLink(it.sourceUrl).orEmpty()) }
fun parseTournamentFile(text: String): TournamentFile = GameJson.decodeFromString(TournamentFile.serializer(), text).let { f ->
    f.copy(sourceUrl = safeLink(f.sourceUrl).orEmpty(), tournaments = f.tournaments.map { it.copy(url = safeLink(it.url).orEmpty()) })
}

private fun Double.isShare() = this in 0.0..1.0

/** Problems that make a downloaded file unusable (schema != 1, no format, a share outside 0..1); empty = fine. */
fun usageProblems(f: UsageFile): List<String> {
    val p = mutableListOf<String>()
    if (f.schema != META_SCHEMA) p += "unsupported schema ${f.schema}"
    val formats = listOfNotNull(f.doubles, f.singles)
    if (formats.isEmpty()) p += "no format"
    formats.forEach { fmt ->
        if (fmt.pokemon.isEmpty()) p += "${fmt.format}: no Pokémon"
        if ((fmt.itemUsage + fmt.abilityUsage + fmt.moveUsage).any { !it.pct.isShare() }) p += "${fmt.format}: an overall share outside 0..1"
        fmt.pokemon.forEach { m ->
            val shares = listOfNotNull(m.usage, m.prevUsage, m.lead, m.otherItems, m.otherSpreads) + m.trend.filterNotNull() +
                (m.abilities + m.items + m.moves + m.teammates).map { it.p } + m.spreads.map { it.p }
            if (shares.any { !it.isShare() }) p += "${fmt.format}/${m.id}: a share outside 0..1"
        }
    }
    return p
}

fun tournamentProblems(f: TournamentFile): List<String> {
    val p = mutableListOf<String>()
    if (f.schema != META_SCHEMA) p += "unsupported schema ${f.schema}"
    f.tournaments.forEach { t ->
        if (t.id.isBlank()) p += "a tournament without an id"
        if (t.teams.any { it.slots.size > TEAM_SIZE }) p += "${t.id}: a team with more than $TEAM_SIZE slots"
    }
    return p
}
