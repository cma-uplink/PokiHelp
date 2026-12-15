package app.pokihelp.feature.teams

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.components.PixelFilterChip

private val PLACING = Regex("(.+) · (\\d+(?:st|nd|rd|th))")

/** A copied tournament team's name with its placing first ("1st · Friday Fight Night"), so cutting a long event name never hides it. */
fun teamLabel(name: String): String = PLACING.matchEntire(name)?.let { (it.groupValues[2] + " · " + it.groupValues[1]) } ?: name.ifBlank { "Untitled team" }

/** Whether one row of chips holds every name: 8.5dp a character in the label style (Departure Mono 13sp), 36 for the chip's padding and check, 8 between. */
internal fun teamsFitAsChips(names: List<String>, widthDp: Float, fontScale: Float): Boolean =
    names.sumOf { it.length * 8.5 * minOf(fontScale, ChromeMaxFontScale) + 44 } - 8 <= widthDp

/** The team choice as one row: a chip per team when they all fit, else one field that opens the list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TeamChoiceRow(names: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) = BoxWithConstraints(modifier) {
    if (teamsFitAsChips(names, maxWidth.value, LocalDensity.current.fontScale)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            names.forEachIndexed { i, n -> PixelFilterChip(n, i == selected, { onSelect(i) }) }
        }
        return@BoxWithConstraints
    }
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField("Team", names.getOrElse(selected) { "Choose a team" }, { open = true })
    if (open) ActionSheet("Choose a team", names.mapIndexed { i, n ->
        SheetAction(n, if (i == selected) PixelIcons.check else PixelIcons.teams) { onSelect(i) }
    }) { open = false }
}

/** [TeamChoiceRow] over the saved teams, in the store's order; used by Stat tiers, Counters, the watchlist and the planner. */
@Composable
fun TeamPickerRow(teams: List<Team>, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) =
    TeamChoiceRow(teams.map { teamLabel(it.name) }, teams.indexOfFirst { it.id == selectedId }, { onSelect(teams[it].id) }, modifier)
