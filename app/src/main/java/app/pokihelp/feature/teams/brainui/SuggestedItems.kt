package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.domain.brain.ItemAdvice
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.teams.TeamEditorUiState

/** The brain's own item picks for one slot, with the usage they came from. */
internal class SuggestedItemsState(val load: Load<ItemAdvice>, val usage: SlotUsage?)

@Composable
internal fun rememberSuggestedItems(data: GameData, state: TeamEditorUiState, index: Int): SuggestedItemsState? {
    if (!EDITOR_BRAIN_READY) return null
    val vm = rememberEditorBrain(data, state)
    val load by remember(vm, index) { vm.items(index) }.collectAsStateWithLifecycle(Load.Loading)
    val popular by remember(vm, index) { vm.popular(index) }.collectAsStateWithLifecycle(Load.Loading)
    return SuggestedItemsState(load, (popular as? Load.Ready)?.value?.usage)
}

/**
 * H9, the top of the item sheet; the sheet shows it only while its search is empty (spec 8.4). [skip]: items the sheet lists itself
 * above. [showSource]: false when the sheet ends in the same source's credit already (A8: once per screen).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ColumnScope.SuggestedItems(picks: SuggestedItemsState, data: GameData, state: TeamEditorUiState, index: Int, skip: Set<String> = emptySet(), showSource: Boolean = true, onPick: (String) -> Unit) {
    val stones = remember(data) { megaStoneUsers(data) }
    val dont = LocalDontSuggest.current
    val fire = rememberFeedback()
    val l = picks.load
    val rows = (l as? Load.Ready)?.value?.let { suggestedItemRows(it, state.team.slots, index, data, stones) }.orEmpty().filter { it.id !in skip } // the picker already lists these, with their shares
    val taken = (l as? Load.Ready)?.value?.let { betterButTakenText(it, state.team.slots, data) }
    if (l is Load.Ready && rows.isEmpty() && taken == null) return
    SectionLabel("Suggested")
    when (l) {
        Load.Loading -> BrainLoading(1)
        Load.Failed -> BrainUnavailable()
        is Load.Ready -> {
            val anyUsage = rows.any { it.usage != null }
            rows.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).combinedClickable(
                        role = Role.Button, onLongClickLabel = DONT_SUGGEST.takeIf { dont != null },
                        onLongClick = dont?.let { d -> { fire(Feedback.LongPress); d.ask(listOf(BlockTarget(BlockKind.ITEM, r.id, r.name))) } },
                    ) { fire(Feedback.Tap); onPick(r.id) }.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    ItemTile(r.id, state.megaTypes[r.id])
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(r.usage?.let { "${r.name} ${Math.round(it * 100)}% of its sets" } ?: r.name, style = MaterialTheme.pokiType.cardTitle)
                        if (anyUsage && r.usage == null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                GuessTag()
                                Text("App's pick", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        // A usage row's share is in its name; its other reasons follow.
                        r.reasons.filter { r.usage == null || it.key != "usage:item" }.take(2).forEach { Text(it.text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                PixelDivider()
            }
            taken?.let { ReasonLine(Reason("taken", it), Modifier.padding(vertical = Spacing.sm)) }
            val usage = picks.usage
            if (anyUsage && usage != null && showSource) {
                if (usage.live) DataSourceLine(usage.source, null, null, Modifier.padding(vertical = Spacing.sm), url = BATTLE_DATA_SITE)
                else Text(usage.source, Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
