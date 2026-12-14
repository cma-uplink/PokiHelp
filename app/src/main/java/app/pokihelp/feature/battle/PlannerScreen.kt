package app.pokihelp.feature.battle

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.placeholder.ComingSoonScreen

/** Gates the bring-4 planner and meta check (H13). SP5 sets it to true in its last commit. */
const val BATTLE_READY = false

/** H13, route PLANNER; the editor's "Battle plan" card. Stub until SP5. */
@Composable
fun PlannerScreen(data: GameData, teamId: String?, metaIndex: Int?) =
    ComingSoonScreen("Battle plans arrive soon", "Pick your 4 against a team.")
