package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme
import kotlin.math.roundToInt

/** Stat Points for one stat: label, 0..[max] slider, mono value pill. The caller enforces the total budget. */
@Composable
fun SpSlider(label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.widthIn(min = 56.dp), style = MaterialTheme.typography.labelLarge)
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..max.toFloat(),
            modifier = Modifier.weight(1f).semantics { contentDescription = label; stateDescription = "$value of $max SP" },
        )
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface) {
            Text(
                value.toString(), Modifier.widthIn(min = 40.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SliderSamples() = Column(Modifier.padding(16.dp)) {
    SpSlider("Atk SP", 32, {})
    SpSlider("HP SP", 0, {})
}

@Preview(showBackground = true) @Composable private fun SpSliderLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { SliderSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun SpSliderDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { SliderSamples() } }
