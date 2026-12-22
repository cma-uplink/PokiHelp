package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.roundToInt

internal fun spFraction(value: Int, max: Int): Float = value.toFloat() / max

internal fun spFromFraction(f: Float, max: Int): Int = (f * max).roundToInt().coerceIn(0, max)

/** Stat Points for one stat: label, 0..[max] slider, value tile, on one 48dp row. The caller enforces the total budget. */
@Composable
fun SpSlider(label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32, height: Dp = 48.dp) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(label, Modifier.widthIn(min = 52.dp), style = MaterialTheme.pokiType.body)
        PixelSlider(value, onValueChange, max, label, "$value of $max SP", Modifier.weight(1f), height)
        // A small read-out tile (the slider is the touch target), tabular so the row does not shift as the value changes.
        Box(Modifier.widthIn(min = 36.dp).heightIn(min = 28.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.inverseSurface, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 0.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(0.dp),
        ), contentAlignment = Alignment.Center) {
            Text(value.toString(), Modifier.padding(horizontal = 6.dp), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium, color = c.inverseOnSurface, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun SpSliderSamples() = Column(Modifier.padding(16.dp)) {
    SpSlider("Atk", 20, {})
    SpSlider("HP", 0, {})
}

@Preview(showBackground = true) @Composable private fun SpSliderLight() = PokiHelpTheme(darkTheme = false) { Surface { SpSliderSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SpSliderDark() = PokiHelpTheme(darkTheme = true) { Surface { SpSliderSamples() } }
