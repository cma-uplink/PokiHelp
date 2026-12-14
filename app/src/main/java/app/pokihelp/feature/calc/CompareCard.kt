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
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName

/** Spec 4: the pinned attacker A and the live attacker B against the same defender. Rows on Compact, columns on wider screens. */
@Composable
internal fun CompareCard(lines: List<CompareLine>, actions: CalcActions, modifier: Modifier = Modifier) {
    val wide = LocalWidthClass.current != WidthClass.Compact
    SectionCard("Compare", modifier, icon = VoxelIcons.calc, trailing = { PixelIconButton(PixelIcons.cross, "Close compare", actions::onCloseCompare) }) {
        // Density pass: A | B side by side at every width (was stacked on Compact), then a small Swap.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { lines.forEach { CompareSide(it, Modifier.weight(1f)) } }
        PixelButton("Swap", actions::onSwapCompare, style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, spokenText = "Swap A and B")
    }
}

@Composable
private fun CompareSide(line: CompareLine, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PixelText(line.label, spokenText = "Side ${line.label}")
        Text(breakAfterHyphen(line.attacker), Modifier.realName(line.attacker), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(line.move, style = MaterialTheme.typography.bodyMedium)
        Text(line.range, style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.Medium)
        KoVerdictBadge(line.badge, line.kind, compact = true)
    }
}
