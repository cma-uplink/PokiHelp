package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.designsystem.components.SelectRow

/** Field icons shown in the Conditions row at most; the words name every condition. */
internal const val CONDITION_ICONS = 2

/** The weather and terrain icons for the Conditions row, in that order; none for no weather or terrain. */
internal fun conditionIcons(weather: Weather, terrain: Terrain): List<ImageVector> = listOfNotNull(FieldIcons.of(weather), FieldIcons.of(terrain)).take(CONDITION_ICONS)

/**
 * The one Conditions row Speed and Damage share (A4): "Conditions  [sun] [terrain] Sun, Psychic Terrain ▾", the app's raised picker
 * field with the weather and terrain as their pixel icons. Collapsed, it is all either tab shows of its conditions: Damage opens its
 * sheet from it, Speed opens its switches under it.
 */
@Composable
internal fun ConditionsField(words: String, icons: List<ImageVector>, onClick: () -> Unit, modifier: Modifier = Modifier) = SelectRow(
    "Conditions", words, onClick, modifier.fillMaxWidth(),
    leading = icons.takeIf { it.isNotEmpty() }?.let { shown ->
        {
            Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                shown.forEach { FieldIcon(it, size = 20.dp) }
            }
        }
    },
)
