package app.pokihelp.feature.teams.brainui

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState

/** Gates the brain in the editor and Best 6 (H6-H10). SP4 sets it to true in its last commit. */
const val EDITOR_BRAIN_READY = false

/** H6, the editor's Overview after the note card. Stub until SP4: draws nothing. */
@Composable
fun EditorBrainOverview(data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, onOpenWeakness: (String) -> Unit, onOpenCounters: (String) -> Unit) {}
