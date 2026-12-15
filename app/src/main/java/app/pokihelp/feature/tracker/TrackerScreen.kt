package app.pokihelp.feature.tracker

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates the battle tracker (P6) and its entry points. PT4 sets it to true in its last commit. */
const val TRACKER_READY = false

/** P6, route TRACKER. */
@Composable
fun TrackerScreen(data: GameData, teamId: String?, onOpenPokemon: (String) -> Unit, onOpenMatch: (String) -> Unit, onSwitchTool: (String) -> Unit) =
    ComingSoonScreen("Battle tracker arrives soon", "Track a live battle and narrow their sets.")
