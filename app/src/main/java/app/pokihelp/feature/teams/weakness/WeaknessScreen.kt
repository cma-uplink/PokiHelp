package app.pokihelp.feature.teams.weakness

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates the weakness drill-down and matchup finder (H11-H12). SP3 sets it to true in its last commit. */
const val WEAKNESS_READY = false

/** H11, route WEAKNESS; opened from the editor's weakness rows. Stub until SP3. */
@Composable
fun WeaknessScreen(data: GameData, teamId: String, type: String, onOpenMatchFinder: (types: List<String>, teamId: String) -> Unit, onOpenPokemon: (String) -> Unit) =
    ComingSoonScreen("Weakness details arrive soon", "See who is weak, what hits them and how to fix it.")
