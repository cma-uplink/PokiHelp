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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.LocalMetaSource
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

/** The Summary tab's grade with its strongest and weakest part. [left]: choices still open, so the grade isn't final. [pending]: the brain is still loading. */
@Composable
fun GradeCard(score: TeamScore?, left: Int, pending: Boolean) = PixelCard {
    val sample = score != null && usesSampleThreats(score)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelText("Team grade", Modifier.weight(1f).semantics { heading() }, maxLines = Int.MAX_VALUE)
        if (sample) SampleTag()
    }
    if (score == null && pending) BrainLoading()
    else if (score == null) BrainUnavailable()
    else {
        GradeBlock(gradeView(score), partHighlights(score, partName()) + listOfNotNull(weakestWhy(score)))
        if (left > 0 && score.grade != null) Text("Not final: $left ${if (left == 1) "thing is" else "things are"} left to do.", style = MaterialTheme.pokiType.body)
        if (sample) Text(LocalMetaSource.current.let { gradedAgainst(it.isSample, it.teams) }, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ScoreDetails(score)
    }
}

/** The brain's threats by their own name ([brainThreatsLabel]); every other part by its label. */
@Composable
private fun partName(): (Part) -> String = LocalMetaSource.current.isSample.let { sample -> { if (it == Part.THREATS) brainThreatsLabel(sample) else it.label } }

/** Collapsed by default: per part "Type balance 12 of 18", a block bar and its reasons. */
@Composable
private fun ScoreDetails(score: TeamScore) {
    var open by rememberSaveable { mutableStateOf(false) }
    DashedDivider()
    ExpandHeader("Score details", null, open) { open = !open }
    val name = partName()
    if (open) score.parts.forEach { p ->
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(name(p.part), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                Text(partLine(p.points, p.max), style = MaterialTheme.pokiType.table14)
            }
            if (p.max > 0) PixelProgressBar((p.points / p.max).toFloat().coerceIn(0f, 1f)) // the Mega part is a penalty only: no bar
            ReasonList(p.reasons)
        }
    }
}
