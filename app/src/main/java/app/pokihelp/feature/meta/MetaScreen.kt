package app.pokihelp.feature.meta

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates the Meta tab and the tournament screen (P1, P2). PT5 sets it to true in its last commit. */
const val META_READY = false

/** P1, the Meta tab (shown instead of the coming-soon page once [META_READY]). */
@Composable
fun MetaScreen(
    data: GameData, onOpenPokemon: (String) -> Unit, onOpenTournament: (String) -> Unit, onOpenTeam: (String) -> Unit,
    onOpenCounters: (threat: String, team: String) -> Unit,
) = ComingSoonScreen("Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.")
