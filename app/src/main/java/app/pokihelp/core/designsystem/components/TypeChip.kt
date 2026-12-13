package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PokiHelpTheme

enum class ChipSize(val height: Dp) { Sm(22.dp), Md(28.dp) }

/** Always shows the type name, so color is never the only signal. */
@Composable
fun TypeChip(type: String, size: ChipSize = ChipSize.Md) {
    val c = LocalPokiTypeColors.current[type]
    Box(
        Modifier.height(size.height).background(c.chip, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = if (size == ChipSize.Sm) 8.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            type.replaceFirstChar { it.uppercase() },
            color = c.onChip,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Preview(showBackground = true) @Composable private fun TypeChipLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { TypeChip("fire"); }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun TypeChipDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { TypeChip("water", ChipSize.Sm) }
