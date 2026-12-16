package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.metaThreatsLine
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.CheckItem
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY

/** Gates the brain in the editor and Best 6 (H6-H10). SP4 sets it to true in its last commit. */
const val EDITOR_BRAIN_READY = true

/** The Summary tab's first card: Team grade, checklist with fixes, score details. [load] comes from the page's one analysis. */
@Composable
fun EditorBrainOverview(load: Load<BrainOverview>, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, onOpenWeakness: (String) -> Unit, onOpenCounters: (String) -> Unit) {
    val vm = rememberEditorBrain(data, state)
    val message by vm.message.collectAsStateWithLifecycle()
    var fixing by rememberSaveable { mutableStateOf<Int?>(null) } // index of the checklist row whose fixes are open
    val ready = (load as? Load.Ready)?.value
    PixelCard {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelText("Team grade", Modifier.weight(1f).semantics { heading() }, maxLines = Int.MAX_VALUE)
            if (ready != null && usesSampleThreats(ready.score)) SampleTag()
        }
        BrainMessage(vm, message)
        when (val l = load) {
            Load.Loading -> BrainLoading(3)
            Load.Failed -> BrainUnavailable()
            is Load.Ready -> {
                GradeBlock(gradeView(l.value.score), partHighlights(l.value.score))
                if (ready != null && usesSampleThreats(ready.score)) Text(
                    metaThreatsLine(LocalMetaSource.current) + ".", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PixelText("Checklist", Modifier.padding(top = Spacing.xs).semantics { heading() })
                l.value.checklist.forEachIndexed { i, item ->
                    CheckRow(item, visibleFixes(item.fixes, WEAKNESS_READY).isNotEmpty()) { fixing = i }
                }
                ScoreDetails(l.value.score)
            }
        }
    }
    val item = fixing?.let { ready?.checklist?.getOrNull(it) }
    if (item != null) FixSheet(item, data, state, onDismiss = { fixing = null }) { fix ->
        fixing = null
        when (fix) {
            is Fix.OpenWeakness -> onOpenWeakness(fix.type)
            is Fix.OpenCounters -> onOpenCounters(fix.threatId)
            else -> vm.say(applyFix(fix, state.team.slots, data, actions))
        }
    }
}

/** The kind with its status tag, then the text (wrapping) with a compact Fix button when there is something to apply. */
@Composable
private fun CheckRow(item: CheckItem, canFix: Boolean, onFix: () -> Unit) {
    val label = if (item.kind == CheckKind.THREATS) brainThreatsLabel(LocalMetaSource.current.isSample) else item.kind.label
    DashedDivider()
    // Two columns on every row: what it is at the left, its status and Fix at the right.
    Column {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
            CheckStatusTag(item.status)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(item.text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (canFix) PixelButton("Fix", onFix, style = PixelButtonStyle.Secondary, spokenText = "Fix $label")
        }
    }
}

/** Collapsed by default: per part "Type balance 12 of 18", a block bar and its reasons. */
@Composable
private fun ScoreDetails(score: TeamScore) {
    var open by rememberSaveable { mutableStateOf(false) }
    DashedDivider()
    ExpandHeader("Score details", null, open) { open = !open }
    if (open) score.parts.forEach { p ->
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(if (p.part == Part.THREATS) brainThreatsLabel(LocalMetaSource.current.isSample) else p.part.label, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                Text(partLine(p.points, p.max), style = MaterialTheme.pokiType.table14)
            }
            if (p.max > 0) PixelProgressBar((p.points / p.max).toFloat().coerceIn(0f, 1f)) // the Mega part is a penalty only: no bar
            ReasonList(p.reasons)
        }
    }
}

/** "Fix: No speed control": each fix with what it does, why, and one action button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixSheet(item: CheckItem, data: GameData, state: TeamEditorUiState, onDismiss: () -> Unit, onApply: (Fix) -> Unit) {
    PixelBottomSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            Text("Fix: ${item.text}", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            visibleFixes(item.fixes, WEAKNESS_READY).forEach { fix ->
                DashedDivider()
                FixRow(fix, data, state) { onApply(fix) }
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
        PixelButton(fixButton(fix), onApply, style = PixelButtonStyle.Secondary, spokenText = title)
    }
}
