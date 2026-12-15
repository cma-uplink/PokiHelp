package app.pokihelp.feature.prep

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates the spread optimizer, vs the meta and KO odds (P3-P5) and their entry points. PT3 sets it to true in its last commit. */
const val PREP_READY = false

/** P3, route OPTIMIZER. */
@Composable
fun OptimizerScreen(data: GameData, teamId: String?, slot: Int?) =
    ComingSoonScreen("Spread optimizer arrives soon", "Stat Points that meet your speed, bulk and KO goals.")
