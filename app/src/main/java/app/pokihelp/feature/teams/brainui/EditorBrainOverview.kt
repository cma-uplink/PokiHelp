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
import androidx.compose.runtime.SideEffect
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
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.mascotHeldCue
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.components.PixelDivider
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
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Gates the brain in the editor and Best 6 (H6-H10). SP4 sets it to true in its last commit. */
const val EDITOR_BRAIN_READY = true

/**
 * The Summary tab's grade with its strongest and weakest part. [left]: choices still open, so the grade isn't final. [pending]: the
 * brain is still loading. [bigWeakness]: the Defense headline warns. [settled]: the grade and the weak spots are both this team's.
 */
@Composable
fun GradeCard(score: TeamScore?, left: Int, pending: Boolean, bigWeakness: Boolean = false, settled: Boolean = true, threats: BrainThreats? = null) = PixelCard {
    // The grade and the weak spots arrive apart: the mascot reacts to them together, never to a passing mood in between.
    // Taps only: an automatic bubble would push the cards below while the user works through fixes.
    val mascot = rememberMascotState(MascotScreen.TEAM, autoLines = false) // here, not in the grade row, so it outlives the wait for settled data
    val held = remember { mutableStateOf<MascotCue?>(null) }
    val latest = gradeCardCue(score?.grade, bigWeakness)
    val ready = settled && score != null
    val cue = mascotHeldCue(latest, ready, held.value)
    if (ready) SideEffect { held.value = latest } // written after the composition commits, never from a discarded one
    val counts = score != null && usesSampleThreats(score) // the threats part counts toward the grade
    val sample = counts && (threats?.isSample ?: true)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelText("Team grade", Modifier.weight(1f).semantics { heading() }, maxLines = Int.MAX_VALUE)
        if (sample) SampleTag()
    }
    if (score == null && pending) BrainLoading()
    else if (score == null) BrainUnavailable()
    else {
        GradeBlock(gradeView(score), partHighlights(score, partName(threats)) + listOfNotNull(weakestWhy(score)), cue, mascot)
        if (left > 0 && score.grade != null) Text("Not final: $left ${if (left == 1) "thing is" else "things are"} left to do.", style = MaterialTheme.pokiType.body)
        if (counts) Text(threats?.let { gradedAgainst(it) } ?: LocalMetaSource.current.let { gradedAgainst(it.isSample, it.teams) }, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ScoreDetails(score, threats)
    }
}

/** The brain's threats by their own name ([brainThreatsLabel]); every other part by its label. */
@Composable
private fun partName(threats: BrainThreats?): (Part) -> String = LocalMetaSource.current.isSample.let { sample ->
    { if (it == Part.THREATS) (threats?.let(::brainThreatsLabel) ?: brainThreatsLabel(sample)) else it.label }
}

/** Collapsed by default: per part "Type balance 12 of 18", a block bar and its reasons. */
@Composable
private fun ScoreDetails(score: TeamScore, threats: BrainThreats?) {
    var open by rememberSaveable { mutableStateOf(false) }
    PixelDivider()
    ExpandHeader("Score details", null, open) { open = !open }
    val name = partName(threats)
    if (open) score.parts.forEach { p ->
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(name(p.part), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                Text(partLine(p.points, p.max), style = MaterialTheme.pokiType.numberDense)
            }
            if (p.max > 0) PixelProgressBar((p.points / p.max).toFloat().coerceIn(0f, 1f)) // the Mega part is a penalty only: no bar
            ReasonList(p.reasons)
        }
    }
}

/** The fix sheet for [kind] while it is not null, and for a few seconds what the applied fix did. Sits where that line should show. */
@Composable
internal fun Fixes(kind: CheckKind?, brain: TeamBrain, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav, onClose: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    OutcomeLine(message) { message = null }
    if (kind != null) FixSheet(kind, brain, data, state, actions, nav, onClose) { message = it }
}

/**
 * The fixes for one checklist [kind], worked out only when asked for: they take far longer than the rest of the tab. Applying one
 * goes through the editor, so Undo covers it; [onApplied] gets the outcome in words.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixSheet(
    kind: CheckKind, brain: TeamBrain, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav,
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
        PixelButton(fixButton(fix), onApply, style = PixelButtonStyle.Secondary, spokenText = title)
    }
}
