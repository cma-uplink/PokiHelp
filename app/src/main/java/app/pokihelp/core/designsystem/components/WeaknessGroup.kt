package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** ×4 -> ("×4", "Weak"). Used for the word and TalkBack. */
fun weaknessLabel(multiplier: Double): Pair<String, String> = when (multiplier) {
    4.0 -> "×4" to "Weak"
    2.0 -> "×2" to "Weak"
    0.5 -> "×½" to "Resists"
    0.25 -> "×¼" to "Resists"
    0.0 -> "×0" to "Immune"
    else -> throw IllegalArgumentException("Unsupported multiplier $multiplier")
}

/** The 14-bit pill text: "4×", "2×", "½", "¼", "0". */
fun pillText(multiplier: Double): String = when (multiplier) {
    4.0 -> "4×"
    2.0 -> "2×"
    0.5 -> "½"
    0.25 -> "¼"
    0.0 -> "0"
    else -> throw IllegalArgumentException("Unsupported multiplier $multiplier")
}

/** What TalkBack reads for a multiplier: "4 times", "half", "quarter", "1 time". */
fun multiplierSpoken(multiplier: Double): String = when (multiplier) {
    0.5 -> "half"
    0.25 -> "quarter"
    1.0 -> "1 time"
    else -> "${multiplier.toBigDecimal().stripTrailingZeros().toPlainString()} times"
}

/** One WeaknessGroup card: 48×32 Departure Mono pill (density pass; was 56×40), label word, type chips. An empty [types] list reads "None". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeaknessGroup(multiplier: Double, types: List<String>, modifier: Modifier = Modifier, word: String = weaknessLabel(multiplier).second) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val (bg, fg) = when (multiplier) {
        4.0 -> c.error to c.onError
        2.0 -> c.errorContainer to c.onErrorContainer
        0.5 -> ext.successContainer to ext.onSuccessContainer
        0.25 -> ext.success to ext.onSuccess
        else -> c.inverseSurface to c.inverseOnSurface
    }
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.pixelSurface(
            shape = PixelShapes.c6, fill = ext.slabFill, borderColor = c.outline, shadowColor = ext.cardShadow,
            shadowOffset = 4.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(4.dp), ramp = slabRampFor(ext.slabFill),
        ).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp, 32.dp).pixelSurface(
            shape = PixelShapes.c4, fill = bg, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(2.dp), ramp = slabRampFor(bg),
        ), contentAlignment = Alignment.Center) {
            PixelNumber(pillText(multiplier), fg, capHeight = 13.sp, style = MaterialTheme.pokiType.number22, contentDescription = multiplierSpoken(multiplier))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(word, style = MaterialTheme.pokiType.label, color = c.onSurfaceVariant)
            if (types.isEmpty()) Text("None", style = MaterialTheme.pokiType.body)
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                types.forEach { TypeChip(it, size = ChipSize.Sm) }
            }
        }
    }
}

@Composable
internal fun WeaknessSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
    WeaknessGroup(4.0, listOf("Ice"))
    WeaknessGroup(2.0, listOf("Dragon", "Fairy"))
    WeaknessGroup(0.5, listOf("Fire", "Poison", "Rock"))
    WeaknessGroup(0.25, emptyList())
    WeaknessGroup(0.0, listOf("Electric"))
}

@Preview(showBackground = true, heightDp = 640) @Composable private fun WeaknessLight() = PokiHelpTheme(darkTheme = false) { Surface { WeaknessSamples() } }
@Preview(showBackground = true, heightDp = 640, backgroundColor = 0xFF121430) @Composable private fun WeaknessDark() = PokiHelpTheme(darkTheme = true) { Surface { WeaknessSamples() } }
