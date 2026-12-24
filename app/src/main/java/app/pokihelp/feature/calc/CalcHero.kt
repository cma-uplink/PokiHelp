package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.meta.BestSourceLine

/** The hero's merged speed row: [first] is who moves first, [second] the share of the meta it outspeeds (null without usage data). */
internal data class HeroSpeedLines(val first: String, val second: String?)

/**
 * The Speed number is said once: the first line usually carries it ("Garchomp first · 154 vs 80"); a priority move or a tie
 * does not, so the second line adds it. No usage tag here: the credit under the card names the source.
 */
internal fun heroSpeedLines(state: CalcUiState): HeroSpeedLines {
    val share = state.metaSpeed ?: return HeroSpeedLines(state.speedLine, null)
    val said = Regex("\\b${state.attackerSpeed}\\b").containsMatchIn(state.speedLine)
    val tail = if (said) "" else " · ${state.attackerSpeed} Speed"
    return HeroSpeedLines(state.speedLine, metaSpeedText(share, state.inputs.trickRoom) + tail)
}

/** The usage the credit under the hero names; null when there is no usage for the format at all. */
internal fun heroSourceUsage(state: CalcUiState): BestUsage? = state.usage?.takeIf { it.format != null }

/** Roll columns: all 8 when 8 cells and 7 gaps fit, else 4. */
internal fun rollColumns(availableDp: Float, cellDp: Float, gapDp: Float = 12f): Int =
    if (8 * cellDp + 7 * gapDp <= availableDp) 8 else 4

@Composable
internal fun HeroSpeedRow(state: CalcUiState) {
    val lines = heroSpeedLines(state)
    val m = state.metaSpeed
    var open by rememberSaveable { mutableStateOf(false) }
    val spoken = "Speed: ${lines.first}." + lines.second?.let { " $it." }.orEmpty()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .then(if (m != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Show the list") { open = true } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(PixelIcons.bolt, null)
        Column(Modifier.weight(1f)) {
            Text(lines.first, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
            lines.second?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (m != null) PixelIcon(PixelIcons.chevronRight, null)
    }
    if (open && m != null) MetaSpeedSheet(state, m) { open = false }
}

/** The credit under the hero: live (linked, dated), Smogon, or the Sample tag; nothing without usage. */
@Composable
internal fun HeroSource(state: CalcUiState, modifier: Modifier = Modifier) {
    val b = heroSourceUsage(state) ?: return
    BestSourceLine(b, modifier.padding(horizontal = 4.dp))
}
