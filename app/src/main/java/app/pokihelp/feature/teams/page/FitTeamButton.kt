package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.domain.brain.FitPreview
import app.pokihelp.core.domain.brain.FitResult
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.fitMetaSeeds
import app.pokihelp.core.domain.brain.fitPreview
import app.pokihelp.core.domain.brain.fitTeam
import app.pokihelp.feature.teams.TeamEditorUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Fit team's answer for the preview: the result, the team it was made from, and what would change (null when nothing would). */
internal class FitProposal(val result: FitResult, val team: List<TeamSlot>, val preview: FitPreview?)

/** "Fit team" in the slot editor: [start] works the set out off the main thread, then its preview opens; nothing changes until "Apply changes". */
internal class FitTeamState(val working: Boolean, private val proposal: FitProposal?, private val onClose: () -> Unit, private val tell: (String) -> Unit, val start: () -> Unit) {
    /** The preview while there is one. [onApply] gets the proposal, only onto the team it was made from ([slots] as they are now). */
    @Composable
    fun Preview(data: GameData, brain: TeamBrain?, slots: List<TeamSlot>, onApply: (FitProposal) -> Unit) {
        val p = proposal ?: return
        if (p.preview == null) return
        FitPreviewSheet(p.preview, data, FIT_TEAM, brain, { onClose(); if (slots != p.team) tell(FIT_MOVED) else onApply(p) }, onClose)
    }
}

/** The state of "Fit team" for slot [index]; null while there is no brain or no teammate to fit ([fitTeamShown]). */
@Composable
internal fun rememberFitTeam(brain: TeamBrain?, state: TeamEditorUiState, index: Int, tell: (String) -> Unit): FitTeamState? {
    val team = state.team.slots
    if (brain == null || !fitTeamShown(team, index)) return null
    var working by remember(index) { mutableStateOf(false) }
    var proposal by remember(index) { mutableStateOf<FitProposal?>(null) }
    val scope = rememberCoroutineScope()
    val fire = rememberFeedback()
    // One judge (polish47 P1): Optimize vs meta's sets for this member are worked out once, shortly after the page settles, so Fit
    // team reads them from the cache and stays inside its own budget.
    LaunchedEffect(brain, team, index) {
        delay(FIT_WARM_DELAY_MS)
        withContext(Dispatchers.Default) { runCatching { fitMetaSeeds(brain, team, index) { ensureActive() } } }
    }
    return FitTeamState(working, proposal, { proposal = null }, tell) {
        working = true
        scope.launch {
            val result = try {
                withContext(Dispatchers.Default) {
                    fitTeam(brain, team, index, checkCancel = { ensureActive() })?.let { r ->
                        FitProposal(r, team, if (r.slot == team[index]) null else fitPreview(brain, team, team.toMutableList().also { it[index] = r.slot }) { ensureActive() })
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            working = false
            when {
                result == null -> { fire(Feedback.Reject); tell(FIT_FAILED) }
                result.preview == null || result.preview.members.isEmpty() -> tell(FIT_ALREADY)
                else -> proposal = result
            }
        }
    }
}
