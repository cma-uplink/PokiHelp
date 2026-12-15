package app.pokihelp.feature.meta

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** P2, route TOURNAMENT. Flag: [META_READY]. */
@Composable
fun TournamentScreen(data: GameData, id: String, onOpenTeam: (String) -> Unit, onOpenPokemon: (String) -> Unit) =
    ComingSoonScreen("Tournaments arrive soon", "Top teams from recent tournaments, ready to copy.")
