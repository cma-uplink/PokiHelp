package app.pokihelp.feature.teams.history

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** H15, route TEAM_HISTORY. Stub until SP6. */
@Composable
fun HistoryScreen(data: GameData, teamId: String, onCompare: (a: String, b: String) -> Unit) =
    ComingSoonScreen("Team history arrives soon", "Earlier versions of this team, to restore or compare.")

/** H15, route TEAM_DIFF; [b] may be "now". Stub until SP6. */
@Composable
fun TeamDiffScreen(data: GameData, teamId: String, a: String, b: String) =
    ComingSoonScreen("Comparing versions arrives soon", "What changed between two versions of this team.")
