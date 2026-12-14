package app.pokihelp.feature.teams.history

import androidx.compose.runtime.Composable

/** Gates undo, redo and team history (H14-H15). SP6 sets it to true in its last commit. */
const val HISTORY_READY = false

/** H14, the editor header: Undo, Redo and History. Stub until SP6: draws nothing. */
@Composable
fun EditorHistoryBar(canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit, onHistory: () -> Unit) {}
