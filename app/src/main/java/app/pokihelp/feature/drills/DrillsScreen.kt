package app.pokihelp.feature.drills

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates pro drills (P9) and the quiz card's Pro drills button. PT8 sets it to true in its last commit. */
const val DRILLS_READY = false

/** P9, route DRILLS; [mode] is a DrillMode name, or null for the mode picker. */
@Composable
fun DrillsScreen(data: GameData, mode: String?) = ComingSoonScreen("Pro drills arrive soon", "Speed, OHKO and lead drills from real sets.")
