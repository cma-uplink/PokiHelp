package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FixSearch
import app.pokihelp.core.domain.brain.FoeMatchup
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.worstMatchups
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.NoteRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal const val FIX_BUTTON = "Fix"
internal const val FIX_WORKING = "Looking for a fix…"
internal const val FIX_NONE = "No single change fixes this."
internal const val FIX_OUT_OF_TIME = "Ran out of time looking for a fix."
internal const val FIX_AGAIN = "Keep looking"
internal const val FIX_FAILED = "The search can't run for this team right now. Your team is not changed."

/** What the fix is asked for: the brain, the team, its Built-around anchor and the foe. An answer to another one is never shown. */
internal data class FixRequest(val brain: DefaultTeamBrain, val slots: List<TeamSlot>, val anchor: String?, val foe: String)

internal sealed interface FixUi {
    data object Working : FixUi
    /** [timedOut]: no fix because the time ran out, not because there is none. */
    data class Done(val fix: MatchupFix?, val timedOut: Boolean = false) : FixUi
    data object Failed : FixUi
}

/** The brain's matchup against the foe with the form or species id [foe]; null when it is not one of its top foes. */
internal fun matchupOf(brain: DefaultTeamBrain, slots: List<TeamSlot>, foe: String): FoeMatchup? =
    worstMatchups(brain, slots).firstOrNull { it.foe.form.id == foe || it.foe.id == foe }

/** "Score 88.1 → 90.3": one decimal, as a small gain would read as none. */
internal fun fixScoreLine(f: MatchupFix): String = "Score ${oneDecimal(f.before)} → ${oneDecimal(f.after)}"

private fun oneDecimal(x: Double): String = ((x * 10).roundToInt() / 10.0).toString()

/**
 * One change that beats the foe [name] ([foe]: its form id), worked out when the sheet opens ([FixSearch]) and stopped when it closes. A
 * changed team or brain starts it again, and an answer for the old one is not shown. [onApply] gets the whole team with the change, for
 * one Undo step.
 */
@Composable
internal fun MatchupFixSheet(brain: DefaultTeamBrain, slots: List<TeamSlot>, anchor: String?, foe: String, name: String, onApply: (List<TeamSlot>) -> Unit, onDismiss: () -> Unit) {
    val request = remember(brain, slots, anchor, foe) { FixRequest(brain, slots, anchor, foe) }
    var runs by remember(request) { mutableIntStateOf(0) }
    val search = remember(request) { FixSearch(brain, slots, anchor) } // "Keep looking" carries on from its caches
    val answer by produceState<Pair<FixRequest, FixUi>?>(null, request, runs) {
        value = null
        value = request to try {
            withContext(Dispatchers.Default) {
                var late = false
                FixUi.Done(matchupOf(brain, slots, foe)?.let { m -> search.fix(m, { ensureActive() }, onTimeOut = { late = true }) }, late)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FixUi.Failed
        }
    }
    PixelBottomSheet(onDismiss, title = "Fix $name") {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            MatchupFixBody(answer?.takeIf { it.first == request }?.second ?: FixUi.Working, brain.context.data, slots, onAgain = { runs++ }) { fix -> onApply(applyChanges(slots, listOf(fix.change))) }
        }
    }
}

/** The sheet's content without the search, for the screenshots. */
@Composable
internal fun MatchupFixBody(ui: FixUi, data: GameData, slots: List<TeamSlot>, onAgain: () -> Unit = {}, onApply: (MatchupFix) -> Unit) {
    val t = MaterialTheme.pokiType
    when (ui) {
        FixUi.Working -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OneLineText(FIX_WORKING, style = t.body)
            PixelProgressBar(null)
        }
        FixUi.Failed -> NoteRow(FIX_FAILED)
        is FixUi.Done -> {
            val fix = ui.fix
            if (fix == null && ui.timedOut) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(FIX_OUT_OF_TIME, Modifier.weight(1f), style = t.body)
                PixelButton(FIX_AGAIN, onAgain, style = PixelButtonStyle.Primary)
            }
            else if (fix == null) Text(FIX_NONE, style = t.body)
            else Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    val swap = fix.change.kind == ChangeKind.SWAP
                    FixSprite(data, slots.getOrNull(fix.change.slot), greyed = swap)
                    if (swap) FixSprite(data, applyChanges(slots, listOf(fix.change))[fix.change.slot])
                    Text(fix.line, Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                }
                Text(fix.fixes, style = t.body)
                fix.costs?.lines()?.forEach { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(fixScoreLine(fix), Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                    PixelButton("Apply", { onApply(fix) }, style = PixelButtonStyle.Primary, spokenText = "Apply: ${fix.line}", feedback = Feedback.Success)
                }
            }
        }
    }
}
