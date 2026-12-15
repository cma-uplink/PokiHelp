package app.pokihelp.feature.export

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates the team sheet (P10) and its entry points. PT9 sets it to true in its last commit. */
const val SHEET_READY = false

/** P10, route TEAM_SHEET. */
@Composable
fun TeamSheetScreen(data: GameData, teamId: String) = ComingSoonScreen("Team sheet arrives soon", "A printable team sheet and cheat sheet.")
