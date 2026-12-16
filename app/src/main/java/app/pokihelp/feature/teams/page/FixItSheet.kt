package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.BrainLoading
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.NotOwnedTag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** The list for [problem]: worked out when opened, for the team as it is now. A tap applies one change as one Undo step. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixItSheet(problem: Problem, input: AnalysisInput, data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, onDismiss: () -> Unit) =
    PixelBottomSheet(onDismiss) {
        val slots = state.team.slots
        val load by produceState<Load<List<FixOption>>>(Load.Loading, problem, slots, input.foes, input.brain, input.doubles) {
            value = try {
                val job = coroutineContext
                Load.Ready(withContext(Dispatchers.Default) { fixOptions(problem, input, slots) { job.ensureActive() } })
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
            Text(problem.button, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            when (val l = load) {
                Load.Loading -> { Muted("Trying each change on your team…"); BrainLoading(3) }
                Load.Failed -> Muted("These can't be worked out right now. Your team is not affected.")
                is Load.Ready -> {
                    if (l.value.isEmpty()) Muted("No change found that fixes this without making the team worse.")
                    else Muted("Each one is tried on your team first. Nothing here makes the grade worse or leaves a foe without an answer.")
                    var shown = -1
                    l.value.forEach { o ->
                        if (o.group != shown) {
                            shown = o.group
                            Text(GROUPS[o.group], Modifier.padding(top = Spacing.xs).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
                        }
                        DashedDivider()
                        OptionRow(o, data, state) { actions.onReplaceTeam(o.team); onDismiss() }
                    }
                }
            }
        }
    }

private val GROUPS = listOf("Change one of yours", "From My Pokémon", "Other Pokémon")

@Composable
private fun OptionRow(o: FixOption, data: GameData, state: TeamEditorUiState, onApply: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    val who = when (val f = o.fix) {
        is Fix.AddPokemon -> data.speciesById[f.suggestion.candidate.speciesId]
        is Fix.AddMove -> state.slots.getOrNull(f.slot)?.species
        is Fix.SetAbility -> state.slots.getOrNull(f.slot)?.species
        is Fix.SetItem -> state.slots.getOrNull(f.slot)?.species
        else -> null
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        if (who != null) SpriteSlot(who.spriteId, who.types.first(), Dense.listSprite, contentDescription = null)
        Text(breakAfterHyphen(o.title), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        if (o.notOwned) NotOwnedTag()
    }
    (o.solves + o.costs).forEach { ChangeLine(it) }
    PixelButton("Use this", onApply, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.check, spokenText = "Use this: ${o.title}")
}

/** A better line with a check, a worse one with a warning: icon and words, never colour alone. */
@Composable
internal fun ChangeLine(c: Change, costWord: Boolean = true) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    PixelIcon(if (c.good) PixelIcons.check else PixelIcons.warn, null, tint = if (c.good) MaterialTheme.pokiColors.success else MaterialTheme.pokiColors.warning)
    Text(if (c.good || !costWord) c.text else "Cost: ${c.text}", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}

/** Before and after (spec 4): up to three lines and Undo, read once by TalkBack. No motion: it is simply there, then gone. */
@Composable
internal fun ChangeStrip(lines: List<Change>, onUndo: () -> Unit, modifier: Modifier = Modifier) = PixelCard(
    modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = "What changed: " + lines.joinToString(". ") { it.text } },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) { lines.forEach { ChangeLine(it, costWord = false) } }
        PixelButton("Undo", onUndo, style = PixelButtonStyle.Secondary, icon = PixelIcons.back)
    }
}
