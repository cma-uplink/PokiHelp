package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.feature.teams.TeamEditorUiState

/** H9, the top of the item sheet; the sheet shows it only while its search is empty. Stub until SP4: draws nothing. */
@Composable
fun ColumnScope.SuggestedItems(data: GameData, state: TeamEditorUiState, index: Int, onPick: (String) -> Unit) {}
