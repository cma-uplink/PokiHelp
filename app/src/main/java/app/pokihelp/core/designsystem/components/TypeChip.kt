package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.ALL_TYPES

/** Handoff TypeChip is 24dp for both sizes; Sm only tightens the side padding. Kept so existing callers compile. */
enum class ChipSize(val height: Dp) { Sm(24.dp), Md(24.dp) }

/** Always shows the type name, so color is never the only signal. 2dp bottom bevel in the type's rim color. */
@Composable
fun TypeChip(type: String, modifier: Modifier = Modifier, size: ChipSize = ChipSize.Md) {
    val c = LocalPokiTypeColors.current[type]
    Box(
        modifier.height(size.height).clip(PixelShapes.c2).background(c.chip)
            .drawBehind { val b = 2.dp.toPx(); drawRect(c.rim, Offset(0f, this.size.height - b), Size(this.size.width, b)) }
            .padding(horizontal = if (size == ChipSize.Sm) 6.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        PixelText(type.replaceFirstChar { it.uppercase() }, color = c.onChip)
    }
}

@Composable
internal fun TypeChipSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    ALL_TYPES.forEach { TypeChip(it) }
}

@Preview(showBackground = true) @Composable private fun TypeChipLight() = PokiHelpTheme(darkTheme = false) { Surface { TypeChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TypeChipDark() = PokiHelpTheme(darkTheme = true) { Surface { TypeChipSamples() } }
