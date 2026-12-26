package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.data.meta.LocalMetaSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.pixelSurface
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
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
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusIcon
import app.pokihelp.core.designsystem.art.PixelImage
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color

/**
 * One reason, kept light (density pass): a 12dp tone icon (decorative: the text says it) and muted 14sp body text that wraps
 * by words (spec 11), so titles and actions lead and reasons recede. [oneLine]: one line that shrinks to a floor, then ends in
 * an ellipsis (the picker's rows).
 */
@Composable
fun ReasonLine(reason: Reason, modifier: Modifier = Modifier, oneLine: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        // Wave 3 item 7: the status system's own glyphs (no yellow warning sign, no blue info circle); a plain note has none.
        if (reason.tone != Tone.INFO) StatusGlyph(reasonTone(reason.tone), Modifier.padding(top = 1.dp))
        if (oneLine) OneLineText(reason.text, Modifier.weight(1f), MaterialTheme.pokiType.body, c.onSurfaceVariant)
        else Text(reason.text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
    }
}

/** A reason's tone in the status system: Good, Watch (!), Problem (triangle); a plain note is neutral. */
internal fun reasonTone(tone: Tone): StatusTone = when (tone) {
    Tone.GOOD -> StatusTone.GOOD
    Tone.WARN -> StatusTone.WARN
    Tone.BAD -> StatusTone.BAD
    Tone.INFO -> StatusTone.NEUTRAL
}

/** The ink of a status tone: green, amber, red, or muted for neutral. */
@Composable
fun toneInk(tone: StatusTone): Color = when (tone) {
    StatusTone.GOOD -> MaterialTheme.pokiColors.success
    StatusTone.WARN -> MaterialTheme.pokiColors.warning
    StatusTone.BAD -> MaterialTheme.colorScheme.error
    StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * The status system's glyph on its own (UI audit A5, wave 3 item 7): the check, the "!" or the triangle of [statusIcon], drawn flat
 * in the tone's ink, the same shapes the [StatusBadge] carries. A neutral note gets no glyph, only its space when [keepSpace].
 * Decorative unless [spoken] is given: the words beside it say the state.
 */
@Composable
fun StatusGlyph(tone: StatusTone, modifier: Modifier = Modifier, size: Dp = Dense.glyph, keepSpace: Boolean = false, spoken: String? = null) {
    if (tone == StatusTone.NEUTRAL) {
        if (keepSpace) Spacer(modifier.size(size))
        return
    }
    PixelImage(statusIcon(tone), size, spoken, modifier, tint = toneInk(tone))
}

/** Up to [max] reasons, stacked tight. */
@Composable
fun ReasonList(reasons: List<Reason>, max: Int = Int.MAX_VALUE, modifier: Modifier = Modifier) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) { reasons.take(max).forEach { ReasonLine(it) } }

/**
 * A title (wraps by words) with its action on the same row, at the end, as a compact secondary button (36dp tile, 48dp
 * target); [below] (reasons, notes) sits under the row. Used by fix, tip and suggestion rows. When the row is narrower
 * than [stackUnder] (scaled by the font size) the button drops under [below], so a sprite + name title never breaks mid-word.
 */
@Composable
fun ActionRow(
    button: String, onClick: () -> Unit, modifier: Modifier = Modifier, spokenButton: String = button, shorter: List<String> = emptyList(),
    stackUnder: Dp = 0.dp, below: @Composable () -> Unit = {}, feedback: Feedback? = Feedback.Tap, title: @Composable RowScope.() -> Unit,
) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val stacked = maxWidth < stackUnder * LocalDensity.current.fontScale
    @Composable fun Button() = PixelButton(button, onClick, style = PixelButtonStyle.Secondary, shorter = shorter, spokenText = spokenButton, feedback = feedback)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { title() }
            if (!stacked) Button()
        }
        below()
        if (stacked) Button()
    }
}

/** Rows whose title is a sprite and a name keep the button beside it only from this width (x font scale) up. */
val WIDE_ACTION_ROW = 330.dp

/** UI wave A7/B31: a plain muted tag, words in a thin outline and no dot (the old "● Not owned" read as a radio button). */
@Composable
fun NotOwnedTag(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 24.dp).pixelSurface(shape = PixelShapes.c2, fill = MaterialTheme.pokiColors.cardFill, borderColor = c.outlineVariant, depth = SlabDepth.None)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(NOT_OWNED, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false) }
}

const val NOT_OWNED = "Not owned"

@Composable
/** [label]: what the numbers beside it come from; by default the brain's meta teams ("Sample" or "Tournament"). */
fun SampleTag(modifier: Modifier = Modifier, label: String = LocalMetaSource.current.label) = StatusBadge(label, PixelIcons.info, StatusTone.NEUTRAL, modifier)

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
