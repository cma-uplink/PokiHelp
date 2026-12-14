package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pokiColors

/** At least 52dp track (2dp border + 2dp padding) so each segment is a full 48dp tall target. [showCheck] adds a check icon to the selected segment (icon + word, not color alone). */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    showCheck: Boolean = true,
    contentDescriptions: List<String>? = null,
) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(
        modifier.heightIn(min = 52.dp).height(IntrinsicSize.Min).selectableGroup().pixelSurface(
            shape = PixelShapes.c4, fill = c.surfaceContainerHighest, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(2.dp), ramp = slabRampFor(c.surfaceContainerHighest),
        ).padding(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .then(if (on) Modifier.background(selectedContainerColor, PixelShapes.c2) else Modifier)
                    .selectable(on, role = Role.RadioButton, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val fg = if (on) selectedContentColor else c.onSurfaceVariant
                    if (on && showCheck) PixelIcon(PixelIcons.check, null, tint = fg)
                    // The segment's own description wins when given, so the label text is hidden from TalkBack then.
                    PixelText(label, color = fg, spokenText = contentDescriptions?.get(i) ?: label)
                }
            }
        }
    }
}

@Composable
internal fun SegmentedSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 0, {}, Modifier.fillMaxWidth(), showCheck = false)
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 1, {}, Modifier.fillMaxWidth())
    SegmentedControl(listOf("2v2", "1v1"), 0, {}, Modifier.width(120.dp), showCheck = false, contentDescriptions = listOf("Doubles", "Singles"))
}

@Preview(showBackground = true) @Composable private fun SegLight() = PokiHelpTheme(darkTheme = false) { Surface { SegmentedSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SegDark() = PokiHelpTheme(darkTheme = true) { Surface { SegmentedSamples() } }
