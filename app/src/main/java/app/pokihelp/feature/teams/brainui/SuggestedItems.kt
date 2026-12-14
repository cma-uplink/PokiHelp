package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.TeamEditorUiState

/** H9, the top of the item sheet; the sheet shows it only while its search is empty (spec 8.4). */
@Composable
fun ColumnScope.SuggestedItems(data: GameData, state: TeamEditorUiState, index: Int, onPick: (String) -> Unit) {
    val vm = rememberEditorBrain(data, state)
    val load by remember(vm, index) { vm.items(index) }.collectAsStateWithLifecycle(Load.Loading)
    val stones = remember(data) { megaStoneUsers(data) }
    val l = load
    val rows = (l as? Load.Ready)?.value?.let { suggestedItemRows(it, state.team.slots, index, data, stones) }.orEmpty()
    val taken = (l as? Load.Ready)?.value?.let { betterButTakenText(it, state.team.slots, data) }
    if (l is Load.Ready && rows.isEmpty() && taken == null) return
    SectionHeader("Suggested for this team")
    when (l) {
        Load.Loading -> BrainLoading(1)
        Load.Failed -> BrainUnavailable()
        is Load.Ready -> {
            rows.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onPick(r.id) }.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    ItemTile(r.id, state.megaTypes[r.id])
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(r.name, style = MaterialTheme.pokiType.cardTitle)
                        r.reasons.take(2).forEach { Text(it.text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                DashedDivider()
            }
            taken?.let { ReasonLine(Reason("taken", it), Modifier.padding(vertical = Spacing.sm)) }
        }
    }
}
