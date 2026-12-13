package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.damage.VerdictKind

/** Handoff: Guaranteed OHKO = error, Guaranteed nHKO = primary, % chance = tertiary, survives = neutral; always icon + text. */
@Composable
fun KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (kind) {
        VerdictKind.OHKO -> Triple(c.error, c.onError, R.drawable.ic_warning)
        VerdictKind.GUARANTEED -> Triple(c.primary, c.onPrimary, R.drawable.ic_check)
        VerdictKind.CHANCE -> Triple(c.tertiary, c.onTertiary, R.drawable.ic_schedule)
        VerdictKind.SURVIVES -> Triple(c.surface, c.onSurface, R.drawable.ic_shield)
    }
    Surface(
        modifier, shape = CircleShape, color = bg, contentColor = fg,
        border = if (kind == VerdictKind.SURVIVES) BorderStroke(1.dp, c.outline) else null, // neutral badge needs an edge on tinted cards
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(icon), null, Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun BadgeSamples() = FlowRow(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    KoVerdictBadge("Guaranteed OHKO", VerdictKind.OHKO)
    KoVerdictBadge("Guaranteed 2HKO", VerdictKind.GUARANTEED)
    KoVerdictBadge("7.8% chance to 2HKO", VerdictKind.CHANCE)
    KoVerdictBadge("Survives 5+ hits", VerdictKind.SURVIVES)
}

@Preview(showBackground = true) @Composable private fun BadgeLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { BadgeSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun BadgeDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { BadgeSamples() } }
