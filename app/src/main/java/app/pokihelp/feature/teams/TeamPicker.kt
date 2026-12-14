package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.components.PixelFilterChip

/** One chip per saved team, in the store's order; used by Speed check and Counters. Wraps, so every team stays visible. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamPickerRow(teams: List<Team>, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        teams.forEach { t -> PixelFilterChip(t.name.ifBlank { "Untitled team" }, t.id == selectedId, { onSelect(t.id) }) }
    }
}
