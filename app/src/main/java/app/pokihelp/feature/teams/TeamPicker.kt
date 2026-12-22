package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.remember
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.choiceAction

private val PLACING = Regex("(.+) · (\\d+(?:st|nd|rd|th))")

/** A copied tournament team's name with its placing first ("1st · Friday Fight Night"), so cutting a long event name never hides it. */
fun teamLabel(name: String): String = PLACING.matchEntire(name)?.let { (it.groupValues[2] + " · " + it.groupValues[1]) } ?: name.ifBlank { "Untitled team" }

private const val CHIP_GAP = 8f

/**
 * Whether one row of [widthDp] holds a chip per name, given each name's measured width ([textDp]) and the chip's side padding.
 * Every chip counts the check (16 and its 6 gap), so picking another team never changes the answer; 2 is the chip's edge.
 */
internal fun teamsFitAsChips(textDp: List<Float>, padDp: Float, widthDp: Float): Boolean =
    textDp.sumOf { maxOf(48f, it + 2 * padDp + 24f).toDouble() } + CHIP_GAP * (textDp.size - 1) <= widthDp

/** The team choice as one row: a chip per team when they all fit, else one field that opens the list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TeamChoiceRow(names: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) = BoxWithConstraints(modifier) {
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.pokiType.label
    val density = LocalDensity.current
    val widths = remember(names, label, density, measurer) {
        names.map { with(density) { measurer.measure(it, label.forLabel(it), softWrap = false, maxLines = 1).size.width.toDp().value } }
    }
    if (teamsFitAsChips(widths, narrowPad(10.dp, 8.dp).value, maxWidth.value)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(CHIP_GAP.dp), verticalArrangement = Arrangement.spacedBy(CHIP_GAP.dp)) {
            names.forEachIndexed { i, n -> PixelFilterChip(n, i == selected, { onSelect(i) }) }
        }
        return@BoxWithConstraints
    }
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField("Team", names.getOrElse(selected) { "Choose a team" }, { open = true })
    if (open) ActionSheet("Choose a team", names.mapIndexed { i, n ->
        choiceAction(n, i == selected) { onSelect(i) }
    }) { open = false }
}

/** [TeamChoiceRow] over the saved teams, in the store's order; used by Stat tiers, Counters, the watchlist and the planner. */
@Composable
fun TeamPickerRow(teams: List<Team>, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) =
    TeamChoiceRow(teams.map { teamLabel(it.name) }, teams.indexOfFirst { it.id == selectedId }, { onSelect(teams[it].id) }, modifier)
