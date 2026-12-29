package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.components.HelpSheet
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.dex.spHelp
import app.pokihelp.feature.teams.spOfTotal

/**
 * What the "66/66 SP" by the Stat Points opens: the budget, what a cell shows (base, points, level-50 value, bar), how to edit it, and
 * what the two lines under the stats read ([source]); the worked example is the Pokémon page's ([spHelp]).
 */
internal fun statPointsHelp(maxPerStat: Int, maxTotal: Int, source: String? = null): HelpTopic = HelpTopic(
    "Stat Points",
    listOfNotNull(
        "Champions' version of EVs: $maxTotal SP to spend, up to $maxPerStat in one stat.",
        "Each stat shows its base, the SP it holds (+12) and its value at level 50, as in Champions battles.",
        "The value is green when the nature raises the stat and red when it lowers it. In the bar, green is what the Stat Points add.",
        "Tap a stat to edit it: drag the slider, step with − and +, or type a number.",
        source?.let { "The two lines under the stats read: $it." },
    ),
    spHelp(maxPerStat, maxTotal).example,
)

/** "66/66 SP" at the end of the label: a tap explains Stat Points, how to edit them and what the two lines under them read. */
@Composable
internal fun PointsSpent(sp: Stats, max: Int, perStat: Int, source: String? = null) {
    var help by rememberSaveable { mutableStateOf(false) }
    Box(
        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Explain Stat Points") { help = true }
            .semantics { contentDescription = "${sp.total} of $max Stat Points spent" },
        contentAlignment = Alignment.CenterEnd,
    ) { Text(spOfTotal(sp, max), style = MaterialTheme.pokiType.numberDense, maxLines = 1, softWrap = false) }
    if (help) HelpSheet(statPointsHelp(perStat, max, source)) { help = false }
}
