package app.pokihelp.feature.search

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.MoveCategoryTile
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType

/** A group's name in the eyebrow style and its count, over a 1dp rule; one TalkBack heading ("Pokémon, 20 of 64"). */
@Composable
fun SearchGroupHeader(label: String, count: String, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading(); contentDescription = groupSpoken(label, count) }) {
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Wraps at words and turns Inter above 1.15x, as SectionHeader does.
            label.uppercase().let { caps -> PixelText(caps, Modifier.weight(1f, fill = false), style = t.eyebrowNow(caps), maxLines = Int.MAX_VALUE, spokenText = label) }
            Text(count, style = t.numberDense.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
    }
}

/** A row that opens somewhere: optional 32dp leading art, a title, an optional line under it, and a chevron. One merged button. */
@Composable
fun LinkRow(title: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leading != null) Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { leading() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = t.body, fontWeight = FontWeight.SemiBold)
            if (line != null) Text(line, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A move result: category tile, name, the type's symbol, and the category word at the end. */
@Composable
fun SearchMoveRow(move: Move, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "${move.name}, ${move.type}, ${move.category}" }.padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MoveCategoryTile(move.category, size = 28.dp)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(breakAfterHyphen(move.name), Modifier.weight(1f, fill = false).realName(move.name), style = t.body, fontWeight = FontWeight.SemiBold)
            TypeChip(move.type, size = ChipSize.Symbol)
        }
        Text(move.category, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
