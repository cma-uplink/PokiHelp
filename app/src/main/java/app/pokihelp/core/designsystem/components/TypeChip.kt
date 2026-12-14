package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.SlabRamp
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.domain.ALL_TYPES

/** Md is the 24dp handoff chip; Sm (density pass) is a 20dp chip with an 11sp label for list rows and dense cards. */
enum class ChipSize(val height: Dp) { Sm(20.dp), Md(24.dp) }

/** Always shows the type name, so color is never the only signal. 2dp bottom bevel in the type's rim color. */
@Composable
fun TypeChip(type: String, modifier: Modifier = Modifier, size: ChipSize = ChipSize.Md) {
    val c = LocalPokiTypeColors.current[type]
    val ext = MaterialTheme.pokiColors
    val outline = MaterialTheme.colorScheme.outline
    Box(
        modifier.height(size.height).pixelSurface(
            shape = PixelShapes.c2, fill = c.chip, borderColor = outline, shadowColor = ext.shadow, shadowOffset = 2.dp,
            bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = SlabDepth.Low, ramp = SlabRamp(ext.bevelHi, c.accent, c.rim, outline),
        ).padding(horizontal = if (size == ChipSize.Sm) narrowPad(6.dp, 4.dp) else narrowPad(8.dp, 6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val label = MaterialTheme.pokiType.label
        PixelText(
            type.uppercase(), color = c.onChip, spokenText = type.replaceFirstChar { it.uppercase() },
            style = if (size == ChipSize.Sm) label.scaledBy(11f / LabelSp) else label,
        )
    }
}

@Composable
internal fun TypeChipSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    ALL_TYPES.forEach { TypeChip(it) }
}

@Preview(showBackground = true) @Composable private fun TypeChipLight() = PokiHelpTheme(darkTheme = false) { Surface { TypeChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TypeChipDark() = PokiHelpTheme(darkTheme = true) { Surface { TypeChipSamples() } }
