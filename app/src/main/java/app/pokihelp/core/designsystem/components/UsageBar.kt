package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType

@Composable
fun UsageBar(label: String, percent: Double, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
            Text(formatPercent(percent), style = MaterialTheme.pokiType.numberDense)
        }
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val f = (percent / 100.0).toFloat()
            drawBlockBar(f, f, color, color, c.surfaceContainerHighest, c.outline)
        }
    }
}

@Composable
internal fun UsageBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    UsageBar("Rillaboom", 63.8, color = LocalPokiTypeColors.current["grass"].accent)
    UsageBar("Sneasler", 37.1, color = LocalPokiTypeColors.current["fighting"].accent)
}

@Preview(showBackground = true) @Composable private fun UsageLight() = PokiHelpTheme(darkTheme = false) { Surface { UsageBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun UsageDark() = PokiHelpTheme(darkTheme = true) { Surface { UsageBarSamples() } }
