package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import app.pokihelp.core.designsystem.occurrenceKeys
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.oneFormEach
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.ranked.OneLineText

/** H8, an empty slot's action under "Choose Pokémon": opens "Suggested for slot n" (spec 8.2). "Left to do" shows the outcome. */
@Composable
fun SuggestPokemonButton(data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, onOpenCollection: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val vm = rememberEditorBrain(data, state)
    PixelButton("Suggest", { open = true }, style = PixelButtonStyle.Secondary, icon = PixelIcons.sparkle, spokenText = "Suggest a Pokémon")
    if (open) SuggestSheet(data, state, index, vm, onDismiss = { open = false }, onOpenCollection = { open = false; onOpenCollection() }) { s ->
        val result = applySuggestion(index, s, state.team.slots, data, actions)
        vm.say(result)
        if (result != STALE_FIX) open = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SuggestSheet(
    data: GameData, state: TeamEditorUiState, index: Int, vm: EditorBrainViewModel,
    onDismiss: () -> Unit, onOpenCollection: () -> Unit, onAdd: (Suggestion) -> Unit,
) {
    val load by remember(vm) { vm.gaps() }.collectAsStateWithLifecycle(Load.Loading)
    val brain by vm.brains.collectAsStateWithLifecycle(null)
    PixelBottomSheet(onDismiss) {
        Text(
            "Suggested for slot ${index + 1}", Modifier.padding(horizontal = screenPadding()).semantics { heading() },
            style = MaterialTheme.pokiType.title,
        )
        val pad = Modifier.padding(horizontal = screenPadding(), vertical = Spacing.sm)
        when (val l = load) {
            Load.Loading -> Column(pad) { BrainLoading(4) }
            Load.Failed -> Column(pad) { BrainUnavailable() }
            is Load.Ready -> LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.sm, bottom = 24.dp)) {
                val g = l.value.let { it.copy(owned = it.owned.oneFormEach(data), notOwned = it.notOwned.oneFormEach(data)) }
                item(key = "h:owned") { SectionHeader("From My Pokémon") }
                if (g.ownedCount == 0) item(key = "none") {
                    Column(Modifier.padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text("Mark the Pokémon you have to see them first.", style = MaterialTheme.pokiType.body)
                        PixelButton("My Pokémon", onOpenCollection, style = PixelButtonStyle.Secondary, spokenText = "Open My Pokémon")
                    }
                } else if (g.owned.isEmpty()) item(key = "nofit") {
                    Text("None of your Pokémon can join this team.", Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body)
                }
                val ownedKeys = occurrenceKeys(g.owned.map { it.candidate.speciesId }, "owned:")
                itemsIndexed(g.owned, key = { i, _ -> ownedKeys[i] }) { _, s -> SuggestionRow(s, data) { onAdd(s) }; PixelDivider() }
                item(key = "h:all") { SectionHeader("Best overall", Modifier.padding(top = Spacing.lg)) }
                val notOwnedKeys = occurrenceKeys(g.notOwned.map { it.candidate.speciesId }, "all:")
                itemsIndexed(g.notOwned, key = { i, _ -> notOwnedKeys[i] }) { _, s -> SuggestionRow(s, data) { onAdd(s) }; PixelDivider() }
                item(key = "whynot") {
                    WhyNotRow(brain, data, state.team.slots, index, emptySet()) { w ->
                        val slot = w.slots?.getOrNull(index) ?: return@WhyNotRow
                        onAdd(Suggestion(Candidate(slot, brain?.context?.owned.orEmpty().any { it.speciesId == slot.speciesId }, BuildSource.PROPOSED), (w.after ?: w.before) - w.before, w.wins))
                    }
                }
            }
        }
    }
}

/** Sprite, name, tags, build label, the set (item first), gain, up to 3 reasons and an Add button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SuggestionRow(s: Suggestion, data: GameData, onAdd: () -> Unit) {
    val species = data.speciesById[s.candidate.speciesId] ?: return
    val t = MaterialTheme.pokiType
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(species.spriteId, species.types.first(), Sprites.row, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(breakAfterHyphen(displayName(species)), Modifier.realName(displayName(species)), style = t.cardTitle)
                    if (!s.candidate.owned) NotOwnedTag()
                }
                s.candidate.buildLabel?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                // The set "Add" puts in, item first, as a Best 6 member card shows it: an Iron Ball pick shows its ball here.
                OneLineText(buildSummary(s.candidate.slot, data), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(gainText(s.gain), style = t.numberDense)
        }
        ReasonList(s.reasons, max = 3)
        PixelButton("Add", onAdd, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, spokenText = "Add ${displayName(species)}, ${gainText(s.gain)} points")
    }
}
