package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.SlotTipsState
import app.pokihelp.feature.teams.brainui.SuggestedItemsState

/** The slot editor without the app behind it: no live sets, no hints, no tips, no saved builds. */
internal object NoSlotSources : SlotSources {
    @Composable override fun LoadSets(slot: TeamSlot, data: GameData) = Unit
    @Composable override fun hints(data: GameData, slots: List<TeamSlot>, index: Int, doubles: Boolean) = SlotHints()
    @Composable override fun check(brain: TeamBrain?, slots: List<TeamSlot>, index: Int) = SlotCheck.NONE
    @Composable override fun tips(data: GameData, state: TeamEditorUiState, index: Int, open: Boolean): SlotTipsState? = null
    @Composable override fun items(data: GameData, state: TeamEditorUiState, index: Int): SuggestedItemsState? = null
    @Composable override fun builds(slot: TeamSlot, data: GameData, onApply: (TeamSlot) -> Unit, onMessage: (String) -> Unit): List<SheetAction> = emptyList()
}
