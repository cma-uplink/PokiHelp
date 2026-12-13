package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.roundToInt

internal fun spFraction(value: Int, max: Int): Float = value.toFloat() / max

internal fun spFromFraction(f: Float, max: Int): Int = (f * max).roundToInt().coerceIn(0, max)

/** Stat Points for one stat: label, 0..[max] slider, value tile. The caller enforces the total budget. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpSlider(label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.widthIn(min = 56.dp), style = MaterialTheme.pokiType.body)
        // The thumb/track overload only takes a SliderState (range 0..1). Keep it controlled: always pinned to the caller's value,
        // even when the caller clamps (budget caps) and the Int value does not change.
        val sliderState = remember(max) { SliderState(spFraction(value, max)) }
        val currentValue by rememberUpdatedState(value)
        SideEffect { sliderState.value = spFraction(value, max) }
        Slider(
            state = sliderState,
            onValueChange = { onValueChange(spFromFraction(it, max)); sliderState.value = spFraction(currentValue, max) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = label; stateDescription = "$value of $max SP" },
            thumb = {
                Box(Modifier.size(20.dp, 36.dp).pixelSurface(
                    shape = PixelShapes.c2, fill = c.surfaceContainerLowest, borderColor = c.outline, shadowColor = ext.shadow,
                    shadowOffset = 2.dp, bevel = true, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
                    depth = depthForShadow(2.dp), ramp = slabRampFor(c.surfaceContainerLowest),
                ))
            },
            track = { state ->
                val f = state.value
                Canvas(Modifier.fillMaxWidth().height(16.dp)) { drawBlockBar(f, f, c.primaryContainer, c.primaryContainer, c.surfaceContainerHighest, c.outline) }
            },
        )
        Box(Modifier.widthIn(min = 48.dp).height(44.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.inverseSurface, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 0.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(0.dp), ramp = slabRampFor(c.inverseSurface),
        ), contentAlignment = Alignment.Center) {
            Text(value.toString(), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.pokiType.number22, color = c.inverseOnSurface, textAlign = TextAlign.Center)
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
