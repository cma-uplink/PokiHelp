package app.pokihelp.feature.ranked

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** P8, route SEASONS. Flag: [RANKED_READY]. */
@Composable
fun SeasonsScreen(data: GameData, onOpenMatches: () -> Unit) = ComingSoonScreen("Season goals arrive soon", "Set a rating goal for the season and track it.")
