package app.pokihelp.feature.replay

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates replay review (P7), the Showdown name setting and replay links shared into the app. PT6 sets it to true in its last commit. */
const val REPLAY_READY = false

/** P7, route REPLAY; [link] is the pasted or shared link, if any. */
@Composable
fun ReplayScreen(data: GameData, link: String?, onOpenMatch: (String) -> Unit, onOpenPokemon: (String) -> Unit) =
    ComingSoonScreen("Replay review arrives soon", "Read a Showdown replay turn by turn.")
