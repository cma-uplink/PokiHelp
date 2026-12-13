package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.MoveCategoryColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/** Physical burst / Special rings / Status half-circle, ink icon on the category fill (handoff move category colors). */
@Composable
fun MoveCategoryTile(category: String, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val (fill, icon) = when (category) {
        "Physical" -> MoveCategoryColors.Physical to PixelIcons.physical
        "Special" -> MoveCategoryColors.Special to PixelIcons.special
        else -> MoveCategoryColors.Status to PixelIcons.status
    }
    Box(modifier.size(size).background(fill, PixelShapes.c2).semantics { contentDescription = category }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(16.dp), tint = MoveCategoryColors.OnTile)
    }
}

/** 60dp move row: category tile, name + type chip, PWR / ACC / PP in JetBrains Mono ("—" when the move has none). */
@Composable
fun MoveRow(name: String, type: String, category: String, power: Int, accuracy: Int?, pp: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MoveCategoryTile(category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = t.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TypeChip(type, size = ChipSize.Sm)
        }
        val label = "Power ${if (power > 0) power.toString() else "none"}, accuracy ${accuracy ?: "never misses"}, $pp PP"
        Row(Modifier.semantics(mergeDescendants = true) { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val w = Modifier.width(36.dp)
            Text(if (power > 0) power.toString() else "—", w, style = t.table14, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            Text(accuracy?.toString() ?: "—", w, style = t.table14, color = c.onSurfaceVariant, textAlign = TextAlign.End)
            Text(pp.toString(), w, style = t.table14, color = c.onSurfaceVariant, textAlign = TextAlign.End)
        }
    }
}

@Composable
internal fun MoveRowSamples() = Column(Modifier.padding(16.dp)) {
    MoveRow("Earthquake", "Ground", "Physical", 100, 100, 10)
    DashedDivider()
    MoveRow("Draco Meteor", "Dragon", "Special", 130, 90, 5)
    DashedDivider()
    MoveRow("Protect", "Normal", "Status", 0, null, 10)
}

@Preview(showBackground = true) @Composable private fun MoveRowLight() = PokiHelpTheme(darkTheme = false) { Surface { MoveRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun MoveRowDark() = PokiHelpTheme(darkTheme = true) { Surface { MoveRowSamples() } }
