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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme

/**
 * Handoff StatBar: an 8dp track, [base] filled in [color], and the gain up to [value] in tertiary.
 * Scaled to [max]; 255 keeps nearly every level-50 stat inside the track, and anything higher fills it.
 */
@Composable
fun StatBar(base: Int, value: Int, modifier: Modifier = Modifier, max: Int = 255, color: Color = MaterialTheme.colorScheme.primary) {
    require(max > 0)
    val track = MaterialTheme.colorScheme.surfaceVariant
    val gain = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height / 2)
        fun w(v: Int) = size.width * (v.toFloat() / max).coerceIn(0f, 1f)
        drawRoundRect(track, cornerRadius = r)
        if (value > base) drawRoundRect(gain, size = Size(w(value), size.height), cornerRadius = r)
        drawRoundRect(color, size = Size(w(minOf(base, value)), size.height), cornerRadius = r)
    }
}

@Composable
private fun BarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    StatBar(183, 183)
    StatBar(150, 200)
    StatBar(150, 135)
}

@Preview(showBackground = true) @Composable private fun StatBarLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { BarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun StatBarDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { BarSamples() } }
