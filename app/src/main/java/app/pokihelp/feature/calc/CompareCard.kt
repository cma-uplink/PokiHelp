package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName

/** Spec 4: the pinned attacker A and the live attacker B against the same defender, what differs and B's damage minus A's. */
@Composable
internal fun CompareCard(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier) {
    val lines = state.compare ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionCard("Compare", modifier, icon = VoxelIcons.calc, trailing = {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            HelpButton(COMPARE_HELP)
            PixelIconButton(PixelIcons.swap, "Swap A and B", actions::onSwapCompare)
            PixelIconButton(PixelIcons.cross, "Close compare", actions::onCloseCompare)
        }
    }) {
        Text("A is pinned. Change the attacker below: that is B, on the same defender.", style = MaterialTheme.typography.bodyMedium, color = muted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            CompareSide(lines[0], "A · pinned", Modifier.weight(1f))
            CompareSide(lines[1], "B · now", Modifier.weight(1f))
        }
        state.compareDelta?.let { Text(it, style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.Medium) }
        if (state.compareDiffs.isEmpty()) Text("Nothing differs yet.", style = MaterialTheme.typography.bodyMedium, color = muted)
        else Text(state.compareDiffs.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CompareSide(line: CompareLine, label: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PixelText(label, spokenText = if (line.label == "A") "A, pinned" else "B, now")
        Text(breakAfterHyphen(line.attacker), Modifier.realName(line.attacker), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(line.move, style = MaterialTheme.typography.bodyMedium)
        Text(line.range, style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.Medium)
        KoVerdictBadge(line.badge, line.kind, compact = true)
    }
}
