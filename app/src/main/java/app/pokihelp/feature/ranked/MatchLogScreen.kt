package app.pokihelp.feature.ranked

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates the match log, match stats and season goals (P8) and their entry points. PT7 sets it to true in its last commit. */
const val RANKED_READY = false

/** P8, route MATCHES. */
@Composable
fun MatchLogScreen(
    data: GameData, teamId: String?, onOpenMatch: (String) -> Unit, onOpenStats: (String?) -> Unit, onOpenSeasons: () -> Unit, onTrack: () -> Unit,
) = ComingSoonScreen("Match log arrives soon", "Log your battles and see what works.")

/** P8, route MATCH_EDIT; [id] is "new" to add a match. */
@Composable
fun MatchEditScreen(data: GameData, id: String, onDone: () -> Unit) = ComingSoonScreen("Match log arrives soon", "Log your battles and see what works.")

/** P8, route MATCH_STATS. */
@Composable
fun MatchStatsScreen(data: GameData, teamId: String?, onOpenPokemon: (String) -> Unit) =
    ComingSoonScreen("Match stats arrive soon", "Win rates by team, lead and opponent.")
