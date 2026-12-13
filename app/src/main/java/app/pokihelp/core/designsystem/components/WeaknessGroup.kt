package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme

/** ×4 -> ("×4", "Weak"). */
fun weaknessLabel(multiplier: Double): Pair<String, String> = when (multiplier) {
    4.0 -> "×4" to "Weak"
    2.0 -> "×2" to "Weak"
    0.5 -> "×½" to "Resists"
    0.25 -> "×¼" to "Resists"
    0.0 -> "×0" to "Immune"
    else -> throw IllegalArgumentException("Unsupported multiplier $multiplier")
}

/** One handoff WeaknessGroup row. An empty [types] list reads "None". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeaknessGroup(multiplier: Double, types: List<String>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val grass = LocalPokiTypeColors.current["grass"] // the mock's resist greens are the grass tint pair
    val (label, word) = weaknessLabel(multiplier)
    val (bg, fg) = when (multiplier) {
        4.0 -> c.error to c.onError
        2.0 -> c.errorContainer to c.onErrorContainer
        0.5 -> grass.tint to grass.onTint
        0.25 -> grass.onTint to grass.tint
        else -> c.inverseSurface to c.inverseOnSurface
    }
    Surface(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, shape = MaterialTheme.shapes.medium, color = c.surfaceContainer) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.widthIn(min = 52.dp).heightIn(min = 32.dp).background(bg, MaterialTheme.shapes.small).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = fg, style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(word.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                if (types.isEmpty()) Text("None", style = MaterialTheme.typography.bodyMedium)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { TypeChip(it) }
                }
            }
        }
    }
}

@Composable
private fun GroupSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    WeaknessGroup(4.0, listOf("Ice"))
    WeaknessGroup(0.5, listOf("Fire", "Poison", "Rock"))
    WeaknessGroup(0.25, emptyList())
    WeaknessGroup(0.0, listOf("Electric"))
}

@Preview(showBackground = true) @Composable private fun WeaknessLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { GroupSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun WeaknessDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { GroupSamples() } }
