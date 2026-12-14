package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiColors

/** Handoff StatBar: 10dp block bar (density pass; was 12), [base] in [color] (type accent at call sites), the SP gain up to [value] in success. */
@Composable
fun StatBar(base: Int, value: Int, modifier: Modifier = Modifier, max: Int = 255, color: Color = MaterialTheme.colorScheme.primary) {
    require(max > 0)
    val c = MaterialTheme.colorScheme
    val gain = MaterialTheme.pokiColors.success
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        drawBlockBar(minOf(base, value).toFloat() / max, value.toFloat() / max, color, gain, c.surfaceContainerHighest, c.outline)
    }
}

@Composable
internal fun StatBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val dragon = LocalPokiTypeColors.current["dragon"].accent
    StatBar(150, 150, color = dragon)
    StatBar(150, 200, color = dragon)
    StatBar(150, 135, color = dragon)
}

@Preview(showBackground = true) @Composable private fun StatBarLight() = PokiHelpTheme(darkTheme = false) { Surface { StatBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun StatBarDark() = PokiHelpTheme(darkTheme = true) { Surface { StatBarSamples() } }
