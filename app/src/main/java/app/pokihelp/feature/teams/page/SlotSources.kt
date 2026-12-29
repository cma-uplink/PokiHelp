package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.collection.ownedBuildActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.SlotTipsState
import app.pokihelp.feature.teams.brainui.SuggestedItemsState
import app.pokihelp.feature.teams.brainui.rememberSlotTips
import app.pokihelp.feature.teams.brainui.rememberSuggestedItems
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * What the slot editor shows that the app's stores and engines work out, apart from the editor's layout: the app's own
 * ([AppSlotSources]) read the live sets, the brain and My Pokémon; the design's board tests give ready values.
 */
internal interface SlotSources {
    /** Fetches this species' live sets while the editor is open. */
    @Composable fun LoadSets(slot: TeamSlot, data: GameData)

    /** The two lines under the Stat Points. */
    @Composable fun hints(data: GameData, slots: List<TeamSlot>, index: Int, doubles: Boolean): SlotHints

    /** What the Set check found wrong. */
    @Composable fun check(brain: TeamBrain?, slots: List<TeamSlot>, index: Int): SlotCheck

    /** The tips for the slot; worked out only while [open]. Null when the team brain is not there. */
    @Composable fun tips(data: GameData, state: TeamEditorUiState, index: Int, open: Boolean): SlotTipsState?

    /** The brain's own item picks for the item picker. */
    @Composable fun items(data: GameData, state: TeamEditorUiState, index: Int): SuggestedItemsState?

    /** "Save as my build" and "Use my build", which asks for one when there are several. */
    @Composable fun builds(slot: TeamSlot, data: GameData, onApply: (TeamSlot) -> Unit, onMessage: (String) -> Unit): List<SheetAction>
}

internal object AppSlotSources : SlotSources {
    @Composable override fun LoadSets(slot: TeamSlot, data: GameData) = LoadSheetSets(slot, data)

    @Composable override fun hints(data: GameData, slots: List<TeamSlot>, index: Int, doubles: Boolean): SlotHints = rememberSlotHints(data, slots, index, doubles)

    @Composable override fun check(brain: TeamBrain?, slots: List<TeamSlot>, index: Int): SlotCheck {
        val b = brain as? DefaultTeamBrain ?: return SlotCheck.NONE
        val found by produceState(SlotCheck.NONE, b, slots, index) {
            value = withContext(Dispatchers.Default) {
                try {
                    slotCheck(b, slots, index) { ensureActive() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SlotCheck.NONE
                }
            }
        }
        return found
    }

    @Composable override fun tips(data: GameData, state: TeamEditorUiState, index: Int, open: Boolean): SlotTipsState? = rememberSlotTips(data, state, index, open)

    @Composable override fun items(data: GameData, state: TeamEditorUiState, index: Int): SuggestedItemsState? = rememberSuggestedItems(data, state, index)

    @Composable override fun builds(slot: TeamSlot, data: GameData, onApply: (TeamSlot) -> Unit, onMessage: (String) -> Unit): List<SheetAction> =
        if (COLLECTION_READY) ownedBuildActions(slot, data, onApply, onMessage) else emptyList()
}
