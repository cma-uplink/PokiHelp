package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** The heads over a table's columns: 24dp (28 with large text), captions in soft ink on a 1dp outline line. */
@Composable
fun ColumnHead(modifier: Modifier = Modifier, gap: Dp = 12.dp, content: @Composable RowScope.() -> Unit) = Column(modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().heightIn(min = sectionLineHeight() - 1.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.ProvideTextStyle(MaterialTheme.pokiType.caption) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) { content() }
        }
    }
    PixelDivider(color = MaterialTheme.colorScheme.outline)
}

/** All 16 rolls, eight to a line in 24dp cells, inside a soft edge. */
@Composable
fun RollTable(rolls: List<Int>, modifier: Modifier = Modifier) {
    val edge = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxWidth().background(edge).padding(1.dp).background(MaterialTheme.colorScheme.background).semantics(mergeDescendants = true) {}) {
        rolls.chunked(8).forEach { line ->
            Row(Modifier.fillMaxWidth()) {
                line.forEach { Text("$it", Modifier.weight(1f).padding(vertical = 3.dp), style = MaterialTheme.pokiType.numberDense, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) }
                repeat(8 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * One 36dp line of a dense table: a 28dp sprite, the name (two lines with large text), then the screen's own number cells (52 for usage, 56
 * for its change). [height] is another drawn height: 35 leaves room for a divider under it. A long press peeks the Pokémon.
 */
@Composable
fun DenseTableRow(
    name: String, type: String, spriteId: String?, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 36.dp, onClickLabel: String? = null,
    cells: @Composable RowScope.() -> Unit,
) = Row(
    modifier.fillMaxWidth().heightIn(min = height).pixelClickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick).peekOnRow(spriteId).clearAndSetSemantics { contentDescription = spoken },
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    SpriteSlot(spriteId, type, 28.dp, contentDescription = null)
    Text(name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = if (isLargeText()) 2 else 1, overflow = TextOverflow.Ellipsis)
    cells()
}

/** The event over its teams: 48dp, its name over one caption, on a 1dp outline line. */
@Composable
fun EventLine(name: String, caption: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClickLabel: String? = null, trailing: (@Composable () -> Unit)? = null) = Column(modifier.fillMaxWidth()) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 47.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick) else Modifier).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(caption, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
    PixelDivider(color = MaterialTheme.colorScheme.outline)
}

/** What stays in view over the bottom bar while a long table scrolls: 56dp, container mid, a 1dp outline line on top. */
@Composable
fun PinnedBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
    PixelDivider(color = MaterialTheme.colorScheme.outline)
    Row(Modifier.fillMaxWidth().heightIn(min = 55.dp).padding(start = 16.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

/** A goal and how far it is: its name, where it stands ([value]) and what is wanted ([target], "of 1700"), the bar 6dp under them. Reached: a check and a green bar. */
@Composable
fun GoalLine(name: String, value: String, target: String, fraction: Float, modifier: Modifier = Modifier, reached: Boolean = fraction >= 1f, spoken: String = "$name, $value $target" + if (reached) ", reached" else "") = Column(
    modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (reached) PixelGlyph(Glyphs.check, tint = MaterialTheme.pokiColors.success)
        Text(name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            Text(target, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
    PixelProgressBar(fraction, color = if (reached) MaterialTheme.pokiColors.success else MaterialTheme.pokiColors.value)
}

/** One line of Settings: 48dp with its divider, the name over one caption, then its switch, value or button. */
@Composable
fun SettingsLine(name: String, modifier: Modifier = Modifier, caption: String? = null, trailing: (@Composable () -> Unit)? = null) = Column(modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().heightIn(min = 47.dp).padding(top = 3.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.pokiType.cardTitle)
            if (caption != null) Text(caption, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
    PixelDivider()
}

/** Settings and text pages are at most this wide on a tablet. */
val TextPageMaxWidth = 640.dp

/** What shows over a list while it asks for new data (Z9): 88dp, the mascot, the words and the dots. Without the mascot, the words and the dots. */
@Composable
fun RefreshSpot(modifier: Modifier = Modifier, mascot: Boolean = true) = Row(
    modifier.fillMaxWidth().heightIn(min = 88.dp).background(MaterialTheme.colorScheme.surfaceContainerLow).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
) {
    if (mascot) BittoImage(BittoPose.Idle, Dense.emptyArt)
    Column {
        Text("Checking for new data", style = MaterialTheme.pokiType.cardTitle)
        Box(Modifier.height(16.dp), contentAlignment = Alignment.CenterStart) { LoadingDots() }
    }
}
