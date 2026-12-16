package app.pokihelp.feature.teams.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY
import app.pokihelp.feature.teams.brainui.EditorBrainOverview
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.SuggestPokemonButton

/**
 * The grade, the checklist with its fixes, and what is left to do. It gets the whole [analysis], so a headline about another tab can
 * only repeat that tab's own part; its own [SummaryPart] is there whenever this is shown. [onEdit] opens a slot: its Pokémon sheet, or
 * the picker when empty; a field opens there. [onTab] opens another tab.
 */
@Suppress("UNUSED_PARAMETER") // onTab: the headline rows of T1a
@Composable
internal fun SummaryTab(
    analysis: TeamAnalysis, data: GameData?, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav,
    onEdit: (slot: Int, SheetField?) -> Unit, onTab: (TeamTab) -> Unit,
) {
    val part = analysis.summary ?: return
    val brain = EDITOR_BRAIN_READY && data != null // null in previews: the brain needs the app container
    if (brain) EditorBrainOverview(part.overview?.let { Load.Ready(it) } ?: if (part.brainPending) Load.Loading else Load.Failed, data!!, state, actions, nav.onOpenWeakness, nav.onOpenCounters)
    PixelCard {
        PixelText(if (part.warnings.isEmpty()) "Ready" else "${part.warnings.size} to fix")
        if (part.warnings.isEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.check, "OK", tint = MaterialTheme.pokiColors.success)
            Text("Six legal Pokémon, no clause problems.", style = MaterialTheme.pokiType.body)
        }
        part.warnings.forEach { w ->
            val slot = w.jump
            if (slot == null) NoteRow(w.text)
            else Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open slot ${slot + 1}") { onEdit(slot, w.field) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { NoteRow(w.text) }
                PixelIcon(PixelIcons.chevronRight, null)
            }
        }
        val empty = state.slots.indexOfFirst { it.species == null }
        if (brain && empty >= 0) SuggestPokemonButton(data!!, state, empty, actions, nav.onOpenCollection)
    }
}
