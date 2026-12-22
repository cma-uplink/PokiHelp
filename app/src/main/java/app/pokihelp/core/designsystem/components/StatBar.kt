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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiColors

/** Stat bar: 12dp, one teal fill for [base], the SP gain up to [value] in success. One colour for every stat: length carries the value. */
@Composable
fun StatBar(base: Int, value: Int, modifier: Modifier = Modifier, max: Int = 255) {
    require(max > 0)
    val c = MaterialTheme.colorScheme
    val gain = MaterialTheme.pokiColors.success
    val v = MaterialTheme.pokiColors.value
    val t = MaterialTheme.pokiColors.track
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        drawValueBar(minOf(base, value).toFloat() / max, value.toFloat() / max, v, gain, t, c.outline)
    }
}

@Composable
internal fun StatBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    StatBar(150, 150)
    StatBar(150, 200)
    StatBar(150, 135)
}

@Preview(showBackground = true) @Composable private fun StatBarLight() = PokiHelpTheme(darkTheme = false) { Surface { StatBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun StatBarDark() = PokiHelpTheme(darkTheme = true) { Surface { StatBarSamples() } }
