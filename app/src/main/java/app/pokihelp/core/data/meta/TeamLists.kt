package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.Serializable

/** One tournament's public teams. A team is nine numbers: six indexes into [TeamListFile.species], then wins, losses, ties. */
@Serializable data class TeamListEvent(val date: String /* yyyy-MM-dd */, val players: Int, val teams: List<List<Int>>)

/**
 * team-lists.json: every public team list of the tournaments behind tournaments.json, for counting only (no names, ids,
 * links or placings). Doubles tournaments only. Records include any top-cut matches, and a player who dropped has the
 * record of the rounds they played.
 */
@Serializable
data class TeamListFile(
    val schema: Int, val version: Long, val generatedAt: String,
    val label: String,         // "Limitless"
    val source: String,        // "Limitless tournament results"
    val sourceUrl: String,
    val regulation: String,    // "Reg M-D", for every tournament here
    val species: List<String>, // team species ids (a Mega counts as its team form)
    val tournaments: List<TeamListEvent>, // newest first
)

fun parseTeamListFile(text: String): TeamListFile =
    GameJson.decodeFromString(TeamListFile.serializer(), text).let { it.copy(sourceUrl = safeLink(it.sourceUrl).orEmpty()) }

/** Problems that make a downloaded file unusable; empty = fine. After this, every index is safe to look up. */
fun teamListProblems(f: TeamListFile): List<String> {
    val p = mutableListOf<String>()
    if (f.schema != META_SCHEMA) p += "unsupported schema ${f.schema}"
    f.tournaments.forEachIndexed { i, t ->
        t.teams.forEachIndexed { j, row ->
            val six = row.take(6)
            if (row.size != 9 || row.any { it < 0 } || six.any { it >= f.species.size } || six.distinct().size != 6) p += "tournament $i: team $j is $row"
        }
    }
    return p
}
