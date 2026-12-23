package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.MoveCategoryColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/**
 * Shaded pixel badge: rounded square with a 1 px dark outline, a light band on top and a dark band on the bottom, and the
 * category glyph (burst / ringed orb / half circle) in ink on the fill. Our own drawing.
 */
@Composable
fun MoveCategoryTile(category: String, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val shade = MoveCategoryColors.shade(category)
    val icon = when (category) {
        "Physical" -> PixelIcons.physical
        "Special" -> PixelIcons.special
        else -> PixelIcons.status
    }
    val shape = PixelShapes.c2
    val band = size / 16 // 2 dp at the 32 dp default
    Box(
        modifier.size(size).clip(shape).background(shade.fill)
            .drawBehind {
                val h = band.toPx()
                drawRect(shade.light, Offset.Zero, Size(this.size.width, h))
                drawRect(shade.dark, Offset(0f, this.size.height - h), Size(this.size.width, h))
            }
            .border(1.dp, shade.dark, shape)
            .semantics { contentDescription = category },
        contentAlignment = Alignment.Center,
    ) {
        PixelIcon(icon, null, tint = MoveCategoryColors.OnTile)
    }
}

/**
 * 48dp move row: category tile, name with its 16dp type symbol on the same line, then BP / Acc / PP in 36dp columns ("—" when the move has none).
 * [stacked]: the numbers move to a second line under the name, so a narrow row gives the name its full width.
 */
@Composable
fun MoveRow(name: String, type: String, category: String, power: Int, accuracy: Int?, pp: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, stacked: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MoveCategoryTile(category)
        val nameAndType: @Composable (Modifier) -> Unit = { m ->
            Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // One line, never split mid-word ("Flamethrow/er" at 360 dp x 1.3): shrink to the caption size, then "…".
                Text(
                    name, Modifier.weight(1f, fill = false).realName(name), style = t.bodyLarge, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.bodyLarge.fontSize, stepSize = 0.5.sp),
                )
                TypeChip(type, size = ChipSize.Symbol)
            }
        }
        val label = "Power ${if (power > 0) power.toString() else "none"}, accuracy ${accuracy ?: "never misses"}, $pp PP"
        val numbers: @Composable (Modifier) -> Unit = { m ->
            Row(m.semantics(mergeDescendants = true) { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val w = Modifier.width(36.dp)
                Text(if (power > 0) power.toString() else "—", w, style = t.numberDense, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
                Text(accuracy?.toString() ?: "—", w, style = t.numberDense, color = c.onSurfaceVariant, textAlign = TextAlign.End)
                Text(pp.toString(), w, style = t.numberDense, color = c.onSurfaceVariant, textAlign = TextAlign.End)
            }
        }
        if (stacked) Column(Modifier.weight(1f)) {
            nameAndType(Modifier)
            numbers(Modifier.align(Alignment.End))
        } else {
            nameAndType(Modifier.weight(1f))
            numbers(Modifier)
        }
    }
}

/** The column heads over the BP / Acc / PP columns of [MoveRow]; a screen adds it above its move list. */
@Composable
fun MoveListHeader(modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType.caption
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    // Same 36dp columns and 4dp gaps as the rows, so the heads sit over their numbers.
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("BP", "Acc", "PP").forEach { Text(it, Modifier.width(36.dp), style = t, color = ink, textAlign = TextAlign.End) }
        }
    }
}

@Composable
internal fun MoveRowSamples() = Column(Modifier.padding(16.dp)) {
    MoveRow("Earthquake", "Ground", "Physical", 100, 100, 10)
    PixelDivider()
    MoveRow("Draco Meteor", "Dragon", "Special", 130, 90, 5)
    PixelDivider()
    MoveRow("Protect", "Normal", "Status", 0, null, 10)
}

@Preview(showBackground = true) @Composable private fun MoveRowLight() = PokiHelpTheme(darkTheme = false) { Surface { MoveRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun MoveRowDark() = PokiHelpTheme(darkTheme = true) { Surface { MoveRowSamples() } }
