package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone

/**
 * One reason, kept light (density pass): a 12dp tone icon (decorative: the text says it) and muted 14sp body text that wraps
 * by words (spec 11), so titles and actions lead and reasons recede.
 */
@Composable
fun ReasonLine(reason: Reason, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (icon, tint) = when (reason.tone) {
        Tone.GOOD -> PixelIcons.check to MaterialTheme.pokiColors.success
        Tone.WARN -> PixelIcons.warn to MaterialTheme.pokiColors.warning
        Tone.BAD -> PixelIcons.warn to c.error
        Tone.INFO -> PixelIcons.info to c.onSurfaceVariant
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        PixelIcon(icon, null, Modifier.padding(top = 4.dp), size = 12.dp, tint = tint)
        Text(reason.text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
    }
}

/** Up to [max] reasons, stacked tight. */
@Composable
fun ReasonList(reasons: List<Reason>, max: Int = Int.MAX_VALUE, modifier: Modifier = Modifier) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) { reasons.take(max).forEach { ReasonLine(it) } }

/**
 * A title (wraps by words) with its action on the same row, at the end, as a compact secondary button (36dp tile, 48dp
 * target); [below] (reasons, notes) sits under the row. Used by fix, tip and suggestion rows.
 */
@Composable
fun ActionRow(
    button: String, onClick: () -> Unit, modifier: Modifier = Modifier, spokenButton: String = button, shorter: List<String> = emptyList(),
    below: @Composable () -> Unit = {}, title: @Composable RowScope.() -> Unit,
) = Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { title() }
        PixelButton(button, onClick, style = PixelButtonStyle.Secondary, shorter = shorter, spokenText = spokenButton)
    }
    below()
}

@Composable
fun NotOwnedTag(modifier: Modifier = Modifier) = StatusTag("Not owned", PixelIcons.info, StatusTone.NEUTRAL, modifier)

@Composable
fun SampleTag(modifier: Modifier = Modifier) = StatusTag("Sample", PixelIcons.info, StatusTone.NEUTRAL, modifier)

@Composable
private fun BrainUiSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    ReasonList(
        listOf(
            Reason("a", "Fake Out: Incineroar", 5.0, Tone.GOOD), Reason("b", "Only 2 of 6 can Protect", -1.0, Tone.WARN),
            Reason("c", "No answer to Kingambit", -4.0, Tone.BAD), Reason("d", "Average base stats 541"),
        ),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { NotOwnedTag(); SampleTag() }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun BrainUiLight() =
    PokiHelpTheme(darkTheme = false) { Surface { BrainUiSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun BrainUiDark() =
    PokiHelpTheme(darkTheme = true) { Surface { BrainUiSamples() } }
