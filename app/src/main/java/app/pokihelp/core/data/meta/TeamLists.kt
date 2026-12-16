package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * team-lists.json: for counting only, the team lists from the tournaments in tournaments.json (the biggest recent ones where
 * at least four of the top eight showed a legal team). Doubles only. One pool, with no names, links or placings and nothing
 * that ties a team to its tournament. A record is all the matches Limitless counted, top cut included; a player who dropped
 * has only the rounds played. Losses outnumber wins, because Limitless gives some matches as a loss to both players: compare
 * a win rate with the pool's own average, not with 50%.
 */
@Serializable
data class TeamListFile(
    val schema: Int, val version: Long, val generatedAt: String,
    val label: String,          // "Limitless"
    val source: String,         // "Limitless tournament results"
    val sourceUrl: String,
    val regulation: String,     // "Reg M-D", for every team here
    val from: String, val to: String, // yyyy-MM-dd, the first and last tournament
    val events: Int,            // how many tournaments
    val species: List<String>,  // team species ids (a Mega counts as its team form)
    val teams: List<List<Int>>, // nine numbers each: six indexes into species, then wins, losses, ties
)

fun parseTeamListFile(text: String): TeamListFile =
    GameJson.decodeFromString(TeamListFile.serializer(), text).let { it.copy(sourceUrl = safeLink(it.sourceUrl).orEmpty()) }

/** Problems that make a downloaded file unusable; empty = fine. After this, every index is safe to look up. */
fun teamListProblems(f: TeamListFile): List<String> {
    val p = mutableListOf<String>()
    if (f.schema != META_SCHEMA) p += "unsupported schema ${f.schema}"
    if (f.teams.isEmpty()) p += "no teams"
    if (listOf(f.from, f.to).any { d -> runCatching { LocalDate.parse(d) }.isFailure }) p += "a bad date"
    f.teams.forEachIndexed { i, row ->
        val six = row.take(6)
        if (row.size != 9 || row.any { it < 0 } || six.any { it >= f.species.size } || six.distinct().size != 6) p += "team $i is $row"
    }
    return p
}
