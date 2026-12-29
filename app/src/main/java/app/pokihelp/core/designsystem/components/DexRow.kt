package app.pokihelp.core.designsystem.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection

/** The six stats of a [DexRow] in Pro mode, in the order of its [DexStatCells]. */
private val STAT_WORDS = listOf("HP", "Attack", "Defense", "Special Attack", "Special Defense", "Speed")

/**
 * One Pokémon of the Dex and of every list of holders, learners and users: 56dp (64 with large text) with its divider. Sprite 40, the
 * number ([number] null: no such column), the name with its types and [tag] ("+1 form") on one line, and one value at the end. [share]:
 * the value is a share of sets, in the value colour. [stats]: the Pro row, the number small before the name and the six base stats on a
 * second line. [chosen]: the row whose page is open beside the list, in the selection ink with its notch. A long name ends in "…" before
 * a symbol or the value is touched; before that the tag and the value turn into [shortTag] ("+1") and [shortValue] ("31%"). [end]: something else at the end, in the row's own colours (My Pokémon's number of builds and arrow). TalkBack reads the name first, then number, types, tag, value ([spokenValue]) and "owned".
 */
@Composable
fun DexRow(
    name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier, number: Int? = null, tag: String? = null,
    value: String? = null, spokenValue: String? = value, share: Boolean = false, stats: List<Int>? = null, owned: Boolean = false, shiny: Boolean = false,
    chosen: Boolean = false, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier, divider: Boolean = true,
    shortTag: String? = null, shortValue: String? = null,
    end: (@Composable RowScope.() -> Unit)? = null,
) {
    val t = MaterialTheme.pokiType
    val pick = MaterialTheme.selection
    val soft = if (chosen) pick.content else MaterialTheme.colorScheme.onSurfaceVariant
    val spoken = listOfNotNull(if (shiny) "$name, shiny" else name, number?.let { "number $it" }, types.joinToString(" and ").ifEmpty { null }, tag)
    CompositionLocalProvider(LocalContentColor provides if (chosen) pick.content else LocalContentColor.current) {
        Column(modifier.fillMaxWidth()) {
            Box(if (chosen) Modifier.wider(CHOSEN_REACH).pixelSurface(PixelShapes.c4, pick.fill, pick.fill) else Modifier) {
                if (chosen) SelectedNotch(pick.notch)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = listRowHeight() + if (chosen) 1.dp else 0.dp)
                        .then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick).peekOnRow(spriteId, shiny) else Modifier)
                        .semantics(mergeDescendants = true) { if (chosen) selected = true }
                        .padding(start = if (chosen) CHOSEN_REACH else 0.dp, end = if (chosen) CHOSEN_REACH else 0.dp, top = 7.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DEX_GAP),
                ) {
                    Box {
                        SpriteSlot(spriteId, types.firstOrNull() ?: "normal", Dense.listSprite, spriteModifier, shiny = shiny, contentDescription = null)
                        if (owned) OwnedBadge(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
                    }
                    val inline = stats == null && number != null
                    if (inline) NumberCell("$number", soft)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (stats != null && number != null) Text("$number", Modifier.clearAndSetSemantics {}, style = t.caption, color = soft, maxLines = 1, softWrap = false)
                            NameLine({ Text(
                                name, Modifier.clearAndSetSemantics { this[SemanticsProperties.Text] = spoken.map { AnnotatedString(it) } },
                                style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            ) }, { types.forEach { TypeIcon(it, Modifier.clearAndSetSemantics {}) } }, listOfNotNull(tag, shortTag.takeIf { tag != null }), Modifier.weight(1f, fill = false))
                        }
                        if (stats != null) DexStatCells(
                            stats.map { "$it" }, Modifier.clearAndSetSemantics { text = AnnotatedString(STAT_WORDS.zip(stats).joinToString { (w, n) -> "$w $n" }) }, color = soft,
                        )
                    }
                    if (value != null) FirstWithRoom(NAME_ROOM * LocalDensity.current.fontScale, Modifier.clearAndSetSemantics { contentDescription = spokenValue ?: value }) {
                        listOfNotNull(value, shortValue).forEach {
                            Text(
                                it, Modifier.widthIn(min = VALUE_CELL), style = t.numberDense, fontWeight = FontWeight.SemiBold,
                                color = if (share && !chosen) MaterialTheme.pokiColors.value else Color.Unspecified, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
                            )
                        }
                    }
                    end?.invoke(this)
                }
                // Last in the merged row, so TalkBack reads "..., owned".
                if (owned) Box(Modifier.matchParentSize().semantics { text = AnnotatedString("owned") })
            }
            if (divider && !chosen) PixelDivider()
        }
    }
}

/** The first of [forms] that leaves [room] of the width free, else the last one. */
@Composable
private fun FirstWithRoom(room: Dp, modifier: Modifier, forms: @Composable () -> Unit) = Layout(forms, modifier) { ms, k ->
    val m = ms.firstOrNull { it.maxIntrinsicWidth(k.maxHeight) + room.roundToPx() <= k.maxWidth } ?: ms.last()
    val p = m.measure(k.copy(minWidth = 0, minHeight = 0))
    layout(p.width, p.height) { p.placeRelative(0, 0) }
}

/** A name with its symbols and the first of [tags] that leaves the name whole (the last one when none does); only then the name ends in "…". */
@Composable
private fun NameLine(name: @Composable () -> Unit, symbols: @Composable () -> Unit, tags: List<String>, modifier: Modifier) =
    Layout(listOf(name, symbols, { tags.forEach { MiniTag(it, Modifier.clearAndSetSemantics {}) } }), modifier) { (n, s, t), k ->
        val gap = 6.dp.roundToPx()
        val loose = k.copy(minWidth = 0, minHeight = 0)
        val icons = s.map { it.measure(loose) }
        val left = k.maxWidth - icons.sumOf { it.width + gap }
        val whole = n[0].maxIntrinsicWidth(k.maxHeight)
        val tag = (t.firstOrNull { whole + gap + it.maxIntrinsicWidth(k.maxHeight) <= left } ?: t.lastOrNull())?.measure(loose)
        val all = listOf(n[0].measure(loose.copy(maxWidth = (left - (tag?.let { it.width + gap } ?: 0)).coerceAtLeast(0)))) + icons + listOfNotNull(tag)
        val h = all.maxOf { it.height }
        layout(all.sumOf { it.width } + gap * (all.size - 1), h) { var x = 0; all.forEach { it.placeRelative(x, (h - it.height) / 2); x += it.width + gap } }
    }

/** The heads over [DexRow]s: "No.", "Name" and [value]; [stats] in Pro mode, over their own columns. */
@Composable
fun DexRowHeads(value: String?, modifier: Modifier = Modifier, stats: List<String>? = null, number: Boolean = true) = ColumnHead(modifier, DEX_GAP) {
    Box(Modifier.width(Dense.listSprite))
    if (stats != null) Box(Modifier.weight(1f)) { DexStatCells(stats) }
    else {
        if (number) NumberCell("No.", LocalContentColor.current, MaterialTheme.pokiType.caption)
        Text("Name", Modifier.weight(1f), maxLines = 1, softWrap = false)
    }
    if (value != null) Text(value, maxLines = 1, softWrap = false)
}

/** Six cells of 36dp, right-aligned; they share the width they get when it is less. */
@Composable
private fun DexStatCells(cells: List<String>, modifier: Modifier = Modifier, color: Color = Color.Unspecified) = Row(modifier.widthIn(max = STAT_CELL * 6)) {
    cells.forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = color, textAlign = TextAlign.End, maxLines = 1, softWrap = false) }
}

/** The number's own right-aligned cell; a number wider than the cell reaches into the gap before it, so the names stay in one line. */
@Composable
private fun RowScope.NumberCell(text: String, color: Color, style: androidx.compose.ui.text.TextStyle = MaterialTheme.pokiType.numberDense) = Text(
    text, Modifier.narrower(4.dp).width(NUMBER_CELL).wrapContentWidth(Alignment.End, unbounded = true).clearAndSetSemantics {}, style = style, color = color, maxLines = 1, softWrap = false,
)

private val DEX_GAP = 12.dp
private val NUMBER_CELL = 28.dp
private val VALUE_CELL = 32.dp
/** What the value leaves for the name and its symbols before it takes its short form. */
private val NAME_ROOM = 128.dp
private val STAT_CELL = 36.dp

/** How far the chosen row's ink reaches past the list's own column on each side. */
private val CHOSEN_REACH = 12.dp

/** The content keeps its width but takes [by] less on each side, so the gaps beside it are that much smaller. */
private fun Modifier.narrower(by: Dp): Modifier = layout { m, k ->
    val p = m.measure(k)
    val cut = by.roundToPx()
    layout(p.width - 2 * cut, p.height) { p.placeRelative(-cut, 0) }
}

/** The content is [by] wider on each side than the room it takes. */
internal fun Modifier.wider(by: Dp): Modifier = layout { m, k ->
    val more = by.roundToPx()
    val p = m.measure(k.offset(horizontal = 2 * more).copy(minWidth = k.maxWidth + 2 * more))
    layout(k.maxWidth, p.height) { p.placeRelative(-more, 0) }
}
