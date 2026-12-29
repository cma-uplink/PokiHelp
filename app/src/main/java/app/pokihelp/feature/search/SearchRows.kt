package app.pokihelp.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType

/** A group's name in the eyebrow style and its count, over a 1dp rule; one TalkBack heading ("Pokémon, 20 of 64"). */
@Composable
fun SearchGroupHeader(label: String, count: String, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading(); contentDescription = groupSpoken(label, count) }) {
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Wraps at words and turns Inter above 1.15x, as SectionLabel does.
            label.uppercase().let { caps -> PixelText(caps, Modifier.weight(1f, fill = false), style = t.eyebrowNow(caps), maxLines = Int.MAX_VALUE, spokenText = label) }
            Text(count, style = t.numberDense.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
    }
}

/** One line of a search list, 48dp high: a 20dp place for [icon], then [text]. The whole row is one button. */
@Composable
fun SearchLine(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, spoken: String = text, icon: @Composable () -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick).clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick { onClick(); true } },
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { icon() }
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** A search result with its own page: [title] over one caption line, [leading] art before it and [end] after it. One merged button. */
@Composable
fun ResultRow(
    title: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 48.dp, leading: (@Composable () -> Unit)? = null,
    afterTitle: (@Composable RowScope.() -> Unit)? = null, end: (@Composable () -> Unit)? = null,
) = Row(
    modifier.fillMaxWidth().heightIn(min = height).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}.padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    val t = MaterialTheme.pokiType
    leading?.invoke()
    Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            afterTitle?.invoke(this)
        }
        if (line != null) Text(line, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    end?.invoke()
}

/** A move result: its type, the name with the category badge over what it does, and its power. */
@Composable
fun SearchMoveRow(move: Move, onClick: () -> Unit, modifier: Modifier = Modifier) = ResultRow(
    move.name, move.desc, onClick, modifier.semantics { contentDescription = "${move.type}, ${move.category}" },
    leading = { TypeIcon(move.type) }, afterTitle = { MoveCategorySymbol(move.category) },
    end = { Text(if (move.power > 0) "${move.power} BP" else "–", Modifier.semantics { if (move.power <= 0) contentDescription = "No power" }, style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false) },
)
