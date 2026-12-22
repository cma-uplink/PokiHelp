package app.pokihelp.feature.calc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.koBandOf
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.damage.badgeText

/** What a screen reader hears for the pinned verdict: range, KO word, HP numbers, speed, and the warning when there is one. */
internal fun pinnedVerdictSpoken(state: CalcUiState): String {
    val r = state.result
    return "${formatRange(r.minPercent, r.maxPercent)} of HP, ${badgeText(state.ko)}, ${r.min}–${r.max} of ${r.defenderHp} HP, ${state.speedLine}." +
        state.warning?.let { " Warning: $it." }.orEmpty()
}

/** The short verdict card pinned under the page top once the hero has scrolled away; one tap brings the full result back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PinnedVerdict(state: CalcUiState, onExpand: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val r = state.result
    val band = MaterialTheme.scales.ko.getValue(koBandOf(state.verdict.kind, state.ko?.hits)).band
    val caption = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal)
    val spoken = pinnedVerdictSpoken(state)
    PixelCard(
        modifier.heightIn(min = 80.dp)
            .clickable(role = Role.Button, onClickLabel = "Show the full result", onClick = onExpand)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        kind = CardKind.Hero, band = band,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (state.warning != null) PixelIcon(PixelIcons.warn, null)
            Text(formatRange(r.minPercent, r.maxPercent), Modifier.weight(1f), style = MaterialTheme.pokiType.numberMid, color = c.onSurface, softWrap = false)
            KoVerdictBadge(badgeText(state.ko), state.verdict.kind, hits = state.ko?.hits)
            PixelIcon(PixelIcons.chevronDown, null)
        }
        HpRollBar(r, state.sitrus, labels = false, height = 10.dp)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${r.min}–${r.max} of ${r.defenderHp} HP", style = caption, color = c.onSurfaceVariant)
            Text(state.speedLine, style = caption, color = c.onSurfaceVariant)
        }
    }
}
