package app.pokihelp.feature.prep

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen
import app.pokihelp.feature.calc.CalcInputs

/** P4, route MASS_CALC. Flag: [PREP_READY]. */
@Composable
fun MassCalcScreen(data: GameData, teamId: String?, slot: Int?, onOpenCalc: (CalcInputs) -> Unit) =
    ComingSoonScreen("Vs the meta arrives soon", "One Pokémon against the most used threats, both ways.")
