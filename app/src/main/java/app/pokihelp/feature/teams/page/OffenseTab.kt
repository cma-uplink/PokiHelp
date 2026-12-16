package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.multiplierText
import app.pokihelp.feature.teams.OffenseCoverage
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import kotlinx.coroutines.flow.filter

/** The types the team can't hit hard. */
@Composable
internal fun OffenseTab(part: OffensePart, updating: Boolean) = PixelCard {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelText("Coverage gaps", Modifier.weight(1f))
        UpdatingText(updating)
    }
    Text("The best hit your team's damaging moves land on each single type. Move types only.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val gaps = part.types.filter { it.gap }
    when {
        part.types.isEmpty() -> Text("Add damaging moves to see coverage.", style = MaterialTheme.pokiType.body)
        gaps.isEmpty() -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.check, "OK", tint = MaterialTheme.pokiColors.success)
            Text("No gaps: every type is hit super-effectively.", style = MaterialTheme.pokiType.body)
        }
        else -> gaps.forEach { CoverageRow(it) }
    }
}

@Composable
private fun CoverageRow(cov: OffenseCoverage) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeChip(cov.type, symbol = isRoomyWindow())
        Text("Best ${multiplierText(cov.best)}", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        if (cov.resistsAll) StatusTag("Resists all", PixelIcons.warn, StatusTone.WARN)
    }
}
