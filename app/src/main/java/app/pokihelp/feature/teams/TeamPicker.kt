package app.pokihelp.feature.teams

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberPixelPressed
import app.pokihelp.feature.calc.FitText

private val PLACING = Regex("(.+) · (\\d+(?:st|nd|rd|th))")

/** A copied tournament team's name with its placing first ("1st · Friday Fight Night"), so cutting a long event name never hides it. */
fun teamLabel(name: String): String = PLACING.matchEntire(name)?.let { (it.groupValues[2] + " · " + it.groupValues[1]) } ?: name.ifBlank { "Untitled team" }

/**
 * The team choice on every screen (Q97): one raised field, "Team", the chosen name on one line, a chevron; it opens the list.
 * The name shrinks to the caption size, then ends in "…"; the field speaks it whole.
 */
@Composable
internal fun TeamChoiceRow(names: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, label: String = "Team") {
    var open by rememberSaveable { mutableStateOf(false) }
    val name = names.getOrNull(selected) ?: "Choose a team"
    val c = MaterialTheme.colorScheme
    val body = MaterialTheme.pokiType.body
    val interaction = remember { MutableInteractionSource() }
    val press = rememberPixelPressed(interaction)
    val fire = rememberFeedback()
    // Its own click, not PixelSurface's, so the action can say "Choose a team".
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(interaction, null, role = Role.Button, onClickLabel = "Choose a team") { fire(Feedback.Tap); open = true }
            .semantics { contentDescription = "$label: $name" },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = c.onSurface, border = c.outline, shadow = 2.dp,
        pressed = press, role = null,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp).clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(label, style = body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
            FitText(name, body, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            PixelIcon(PixelIcons.chevronDown, null, size = 16.dp)
        }
    }
    if (open) ActionSheet("Choose a team", names.mapIndexed { i, n ->
        choiceAction(n, i == selected) { onSelect(i) }
    }) { open = false }
}

/** [TeamChoiceRow] over the saved teams, in the store's order; used by Stat tiers, Counters, the watchlist and the planner. */
@Composable
fun TeamPickerRow(teams: List<Team>, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier, label: String = "Team") =
    TeamChoiceRow(teams.map { teamLabel(it.name) }, teams.indexOfFirst { it.id == selectedId }, { onSelect(teams[it].id) }, modifier, label)
