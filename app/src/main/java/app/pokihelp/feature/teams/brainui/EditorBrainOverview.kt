package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.CheckItem
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Gates the brain in the editor and Best 6 (H6-H10). SP4 sets it to true in its last commit. */
const val EDITOR_BRAIN_READY = true

/** What the grade was judged by: opens to list the graded teams when it was judged by whole teams; otherwise the Sample tag's row. */
@Composable
internal fun TeamsRow(threats: BrainThreats?, teams: List<Pair<String, String>>) {
    val line = threats?.let { gradedAgainst(it) } ?: LocalMetaSource.current.let { gradedAgainst(it.isSample, it.teams) }
    val sample = threats?.isSample ?: LocalMetaSource.current.isSample
    var open by rememberSaveable { mutableStateOf(false) }
    val opens = teamsRowOpens(threats, teams.size)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        if (opens) Box(Modifier.weight(1f)) { ExpandHeader(line, null, open, inline = true) { open = !open } }
        else Text(line, Modifier.weight(1f).heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (sample) SampleTag()
    }
    if (opens && open) Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        teams.forEach { (name, mons) ->
            Column {
                Text(name, style = MaterialTheme.pokiType.cardTitle)
                Text(mons, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The fix sheet for [kind] while it is not null ([about]: lines above the fixes, who does the job now), and for a few seconds what the applied fix did. Sits where that line should show. */
@Composable
internal fun Fixes(kind: CheckKind?, brain: TeamBrain, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav, about: List<String> = emptyList(), onClose: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    OutcomeLine(message) { message = null }
    if (kind != null) FixSheet(kind, brain, data, state, actions, nav, about, onClose) { message = it }
}

/**
 * The fixes for one checklist [kind], worked out only when asked for: they take far longer than the rest of the tab. Applying one
 * goes through the editor, so Undo covers it; [onApplied] gets the outcome in words.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixSheet(
    kind: CheckKind, brain: TeamBrain, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav, about: List<String>,
    onDismiss: () -> Unit, onApplied: (String) -> Unit,
) = PixelBottomSheet(onDismiss) {
    val slots = state.team.slots
    val load by produceState<Load<CheckItem?>>(Load.Loading, kind, brain, slots) {
        value = try {
            Load.Ready(withContext(Dispatchers.Default) { brain.checklist(slots).firstOrNull { it.kind == kind } })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Failed
        }
    }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        Text("Fix: ${kind.label}", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        about.forEach { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        when (val l = load) {
            Load.Loading -> BrainLoading(3)
            Load.Failed -> BrainUnavailable()
            is Load.Ready -> {
                val fixes = visibleFixes(l.value?.fixes.orEmpty(), WEAKNESS_READY)
                if (fixes.isEmpty()) Text("No fix found with the Pokémon and moves in this regulation.", style = MaterialTheme.pokiType.body)
                fixes.forEach { fix ->
                    PixelDivider()
                    FixRow(fix, data, state) {
                        onDismiss()
                        when (fix) {
                            is Fix.OpenWeakness -> nav.onOpenWeakness(fix.type)
                            is Fix.OpenCounters -> nav.onOpenCounters(fix.threatId)
                            else -> onApplied(applyFix(fix, slots, data, actions))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FixRow(fix: Fix, data: GameData, state: TeamEditorUiState, onApply: () -> Unit) {
    val title = fixTitle(fix, state.team.slots, data)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.pokiType.cardTitle)
            if (fix is Fix.AddPokemon && !fix.suggestion.candidate.owned) NotOwnedTag()
        }
        ReasonLine(fix.reason)
        PixelButton(fixButton(fix), onApply, style = PixelButtonStyle.Secondary, spokenText = title, feedback = Feedback.Success)
    }
}
