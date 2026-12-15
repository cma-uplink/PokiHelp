package app.pokihelp.feature.prep

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** P5, route KO_ODDS. Flag: [PREP_READY]. */
@Composable
fun KoOddsScreen(data: GameData) = ComingSoonScreen("KO odds arrive soon", "KO chances over two turns, with crits and misses.")
