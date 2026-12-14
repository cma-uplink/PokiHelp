package app.pokihelp.feature.teams.weakness

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** H12, route MATCH_FINDER; also the Dex "By matchup" chip. Stub until SP3. */
@Composable
fun MatchFinderScreen(data: GameData, types: List<String>, mode: String?, teamId: String?, onOpenPokemon: (String) -> Unit) =
    ComingSoonScreen("Find by matchup arrives soon", "Find Pokémon that resist, are immune to or are weak to types.")
