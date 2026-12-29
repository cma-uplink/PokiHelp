package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.NameAndTypes
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.deltaSpoken
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.GapFill
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.oneFormEach
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.EngineGain
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.EngineSheetBody

/** How many Pokémon each part of the sheet shows; "Show all" opens the picker for the rest. */
internal const val SUGGESTED = 3

/** The Summary's gold action while a slot is empty (T3b): opens "Suggested for slot n" (B14). [onShowAll] opens the picker for the slot; "Left to do" shows the outcome. */
@Composable
fun SuggestPokemonButton(data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, onShowAll: () -> Unit, onSay: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PixelButton("Suggest a Pokémon", { open = true }, Modifier.fillMaxWidth())
    if (!open) return
    val vm = rememberEditorBrain(data, state)
    val load by remember(vm) { vm.gaps() }.collectAsStateWithLifecycle(Load.Loading)
    val brain by vm.brains.collectAsStateWithLifecycle(null)
    SuggestSheet(load, brain, data, state.team.slots, index, { open = false }, { open = false; onShowAll() }) { s ->
        val result = applySuggestion(index, s, state.team.slots, data, actions)
        onSay(result)
        if (result != STALE_FIX) open = false
    }
}

/**
 * The best [SUGGESTED] of everything, then of what the user owns, most gained first; the same Pokémon can stand in both. None that would
 * cost score. Forms that play the same (Tatsugiri's: one base species, same types and stats) take one place, the owned one if it is as good.
 */
internal fun suggestedRows(g: GapFill, data: GameData): Pair<List<Suggestion>, List<Suggestion>> {
    fun best(of: List<Suggestion>) = of.filter { it.gain > 0 }.sortedByDescending { it.gain }.oneFormEach(data)
        .distinctBy { s -> data.speciesById[s.candidate.speciesId]?.let { listOf(it.baseSpecies, it.isMega, it.types, it.baseStats) } ?: s.candidate.speciesId }.take(SUGGESTED)
    return best(g.owned + g.notOwned) to best(g.owned)
}

/** "Suggested for slot 5": the best overall, then the best of My Pokémon while the user marks what they have, and the way to everyone else. */
@Composable
internal fun SuggestSheet(
    load: Load<GapFill>, brain: TeamBrain?, data: GameData, slots: List<TeamSlot>, index: Int, onDismiss: () -> Unit, onShowAll: () -> Unit, onAdd: (Suggestion) -> Unit,
) = PixelBottomSheet(onDismiss, title = "Suggested for slot ${index + 1}") {
    EngineSheetBody {
        when (load) {
            Load.Loading -> BrainLoading(4)
            Load.Failed -> { BrainUnavailable(); EngineLinkRow("Show all", null, onShowAll, clickLabel = "Choose a Pokémon yourself") }
            is Load.Ready -> {
                val g = load.value
                val (all, mine) = remember(g, data) { suggestedRows(g, data) }
                val marks = g.ownedCount > 0
                if (all.isEmpty()) Text("No Pokémon raises the score of this team.", Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body)
                else SuggestSection("Best overall", all, data, marks, onAdd)
                if (marks) {
                    if (mine.isEmpty()) Text("None of your Pokémon can join this team.", Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body)
                    else SuggestSection("From My Pokémon", mine, data, false, onAdd, Modifier.padding(top = 12.dp))
                }
                EngineLinkRow("Show all", null, onShowAll, clickLabel = "Open the list of every Pokémon")
                PixelDivider()
                WhyNotRow(brain, data, slots, index, emptySet()) { w ->
                    val slot = w.slots?.getOrNull(index) ?: return@WhyNotRow
                    onAdd(Suggestion(Candidate(slot, brain?.context?.owned.orEmpty().any { it.speciesId == slot.speciesId }, BuildSource.PROPOSED), (w.after ?: w.before) - w.before, w.wins))
                }
            }
        }
    }
}

@Composable
private fun SuggestSection(title: String, list: List<Suggestion>, data: GameData, marks: Boolean, onAdd: (Suggestion) -> Unit, modifier: Modifier = Modifier) {
    SectionLabel(title, modifier)
    list.forEachIndexed { i, s -> if (i > 0) PixelDivider(); SuggestionRow(s, data, marks) { onAdd(s) } }
}

/**
 * One Pokémon to add: its picture, name and types, one reason, "Not owned" ([marks]: the user marks what they have), what it gains and
 * Add. A tap on the row opens why: the build, the set Add puts in and every reason.
 */
@Composable
internal fun SuggestionRow(s: Suggestion, data: GameData, marks: Boolean, onAdd: () -> Unit) {
    val species = data.speciesById[s.candidate.speciesId] ?: return
    val t = MaterialTheme.pokiType
    val name = displayName(species)
    var why by rememberSaveable(name) { mutableStateOf(false) }
    val reason = (s.reasons.firstOrNull { it.tone == Tone.GOOD } ?: s.reasons.firstOrNull())?.text
    val tag = marks && !s.candidate.owned
    val large = isLargeText()
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 56.dp).semantics(mergeDescendants = true) { contentDescription = listOfNotNull(name, reason, NOT_OWNED.takeIf { tag }, deltaSpoken(s.gain)).joinToString(", ") }
                .pixelClickable(role = Role.Button, onClickLabel = "Show why") { why = true }.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(species.spriteId, species.types.first(), Dense.listSprite, contentDescription = null)
            Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NameAndTypes(name, species.types)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    reason?.let { Text(it, Modifier.weight(1f, fill = false), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    if (tag && !large) MiniTag(NOT_OWNED, dense = true)
                }
                if (tag && large) MiniTag(NOT_OWNED)
            }
            EngineGain(s.gain, Modifier.clearAndSetSemantics {})
        }
        PixelButton("Add", onAdd, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Add $name", feedback = Feedback.Success)
    }
    if (why) PixelBottomSheet({ why = false }, title = name) {
        EngineSheetBody {
            val soft = MaterialTheme.colorScheme.onSurfaceVariant
            EngineGain(s.gain, Modifier.padding(bottom = Spacing.sm))
            s.candidate.buildLabel?.let { Text(it, style = t.body, color = soft) }
            // The set "Add" puts in, item first: an Iron Ball pick shows its ball here.
            Text(buildSummary(s.candidate.slot, data), Modifier.padding(bottom = Spacing.sm), style = t.body, color = soft)
            ReasonList(s.reasons)
        }
    }
}
