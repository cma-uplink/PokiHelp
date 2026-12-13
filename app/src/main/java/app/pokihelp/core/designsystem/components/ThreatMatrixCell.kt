package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

enum class ThreatOutcome(val label: String) { Survives("Survives"), KOd("KO'd"), Faster("Faster"), Roll("Roll") }

/** Team calc grid cell: Survives shield / KO'd cross / Faster bolt / Roll clock, icon above the word. */
@Composable
fun ThreatMatrixCell(outcome: ThreatOutcome, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val (bg, fg, icon) = when (outcome) {
        ThreatOutcome.Survives -> Triple(ext.successContainer, ext.onSuccessContainer, PixelIcons.shield)
        ThreatOutcome.KOd -> Triple(c.errorContainer, c.onErrorContainer, PixelIcons.cross)
        ThreatOutcome.Faster -> Triple(c.secondaryContainer, c.onSecondaryContainer, PixelIcons.bolt)
        ThreatOutcome.Roll -> Triple(ext.warningContainer, ext.onWarningContainer, PixelIcons.clock)
    }
    Column(
        modifier.widthIn(min = 72.dp).heightIn(min = 56.dp).semantics(mergeDescendants = true) {}.pixelSurface(
            shape = PixelShapes.c4, fill = bg, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(2.dp), ramp = slabRampFor(bg),
        ).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PixelImage(icon, 16, 16.dp, null, tint = fg)
        Text(outcome.label.uppercase(), style = MaterialTheme.pokiType.pixel16, color = fg, maxLines = 1)
    }
}

@Composable
internal fun ThreatCellSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    ThreatOutcome.entries.forEach { ThreatMatrixCell(it) }
}

@Preview(showBackground = true) @Composable private fun ThreatLight() = PokiHelpTheme(darkTheme = false) { Surface { ThreatCellSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ThreatDark() = PokiHelpTheme(darkTheme = true) { Surface { ThreatCellSamples() } }
