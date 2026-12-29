package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales

/** Points or places gained or lost: the triangle in good or problem, then the number in the same colour. [up] null: no change, soft and without a triangle. */
@Composable
fun ChangeNumber(text: String, up: Boolean?, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.pokiType.caption) {
    val colour = when (up) { null -> MaterialTheme.colorScheme.onSurfaceVariant; true -> MaterialTheme.pokiColors.success; false -> MaterialTheme.colorScheme.error }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (up != null) PixelGlyph(if (up) Glyphs.moveUp else Glyphs.moveDown, tint = colour)
        Text(text, style = style, color = colour, maxLines = 1, softWrap = false)
    }
}

/** Places moved in a ranking, under the rank or the sprite: a 10x6 triangle and the number, as the Usage board has it (the component sheet's is smaller). Decorative: the row says it. */
@Composable
fun RankMove(places: Int, modifier: Modifier = Modifier) {
    if (places == 0) return
    val up = places > 0
    val colour = if (up) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.error
    Row(modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(if (up) Glyphs.moveUp else Glyphs.moveDown, 6.dp, tint = colour)
        Text("${kotlin.math.abs(places)}", style = MaterialTheme.pokiType.caption, color = colour, maxLines = 1, softWrap = false)
    }
}

/** The rows of a list are 56dp high with the 1dp divider under them, or 64 with large text; this is the row without that divider. */
@Composable
fun listRowHeight(): Dp = (if (isLargeText()) 64.dp else Dense.spriteRowMin) - 1.dp

/**
 * One Pokémon in a ranking (A9-12): its rank and places moved, sprite, name with its types over one caption, the value with its
 * change, and the arrow. The row opens the Pokémon (or what [clickLabel] says) and is read as [spoken]. [captionType]: the type of the move the
 * caption names, as its icon. [frameType]: the sprite's
 * frame where [types] are not drawn. [arrow] false: the row picks the Pokémon, it opens nothing. A Pokémon no source ranks has a null [rank].
 */
@Composable
fun RankedPokemonRow(
    rank: Int?, name: String, types: List<String>, spriteId: String?, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    caption: String? = null, captionType: String? = null, frameType: String? = null, clickLabel: String = "Open $name", arrow: Boolean = true, rankMove: (@Composable () -> Unit)? = null, middle: (@Composable () -> Unit)? = null, value: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().heightIn(min = listRowHeight()).pixelClickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick).peekOnRow(spriteId)
            .clearAndSetSemantics { contentDescription = spoken }.padding(top = 7.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.widthIn(min = if (isLargeText()) 28.dp else 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(rank?.toString().orEmpty(), style = t.label, maxLines = 1, softWrap = false)
            rankMove?.invoke()
        }
        SpriteSlot(spriteId, frameType ?: types.firstOrNull() ?: "normal", Dense.listSprite, contentDescription = null)
        Column(Modifier.weight(1f)) {
            NameAndTypes(name, types)
            if (caption != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (captionType != null) TypeIcon(captionType)
                Text(caption, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        middle?.invoke()
        if (value != null) Column(horizontalAlignment = Alignment.End, content = value)
        if (arrow) PixelGlyph(Glyphs.chevronRight, tint = soft)
    }
}

/**
 * One named thing with one line about it: an ability, an item. 48dp, or the sprite row's 56 with a picture ([leading]); [trailing] stands at
 * the end, and [arrow] after it says the row opens a page. [quiet]: the name in soft ink, for something that can't be used yet. With [onClick] the
 * whole row is one button. [tag] is a small tag after the name ("Mega"). [captionLines]: how many lines the caption may take.
 */
@Composable
fun NameCaptionRow(
    name: String, caption: String?, onClick: (() -> Unit)?, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null, quiet: Boolean = false,
    arrow: Boolean = false, divider: Boolean = true, tag: String? = null, captionLines: Int = 1, nameLines: Int = 1, trailing: (@Composable () -> Unit)? = null,
) = Column(modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (leading != null) listRowHeight() else 47.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name, Modifier.weight(1f, fill = false), style = t.cardTitle, color = if (quiet) soft else androidx.compose.ui.graphics.Color.Unspecified,
                    maxLines = nameLines, overflow = TextOverflow.Ellipsis,
                )
                if (tag != null) MiniTag(tag)
            }
            if (!caption.isNullOrEmpty()) Text(caption, style = t.caption, color = soft, maxLines = captionLines, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
        if (arrow) PixelGlyph(Glyphs.chevronRight, tint = soft)
    }
    if (divider) PixelDivider()
}

/**
 * A 48dp row of the page that leads on: [title] with [value] in soft ink at the end and the arrow. [open] null: it opens another page or sheet;
 * true or false: what it holds opens under it, in place. [valueBeside]: the value starts beside the title, in the column a label of 56dp leaves.
 */
@Composable
fun LeadRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, value: String? = null, open: Boolean? = null, leading: (@Composable () -> Unit)? = null, spoken: String? = null, strongValue: Boolean = false, valueBeside: Boolean = false, mark: StatusTone? = null, strong: Boolean = true) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp)
        .pixelClickable(role = Role.Button, onClickLabel = when (open) { null -> null; true -> "Close"; false -> "Open" }, onClick = onClick)
        .semantics(mergeDescendants = true) { if (open != null) stateDescription = if (open) "Open" else "Closed"; if (spoken != null) contentDescription = spoken },
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    leading?.let { Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { it() } }
    mark?.let { statusGlyph(it) }?.let { PixelGlyph(it, 9.dp, tint = statusInk(mark)) }
    Text(title, (if (valueBeside) Modifier.widthIn(min = 56.dp) else Modifier.weight(1f)).padding(start = if (leading != null) 4.dp else 0.dp).then(if (spoken != null) Modifier.clearAndSetSemantics {} else Modifier), style = if (strong) MaterialTheme.pokiType.cardTitle else MaterialTheme.pokiType.body)
    if (value != null) Text(value, if (valueBeside) Modifier.weight(1f) else Modifier, style = if (strongValue) MaterialTheme.pokiType.numberDense else MaterialTheme.pokiType.body, color = if (strongValue) Color.Unspecified else soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    PixelGlyph(when (open) { null -> Glyphs.chevronRight; true -> Glyphs.chevronUp; false -> Glyphs.chevronDown }, tint = soft)
}

/**
 * A name with its types after it, never cut on a phone: one that is too long takes a second line beside the types, and where two lines
 * there are too narrow for its words, the types go under it.
 */
@Composable
fun NameAndTypes(name: String, types: List<String>) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.cardTitle
    // Words are kept whole: a line that breaks inside "Rotom-Wash" is no line.
    fun lines(room: Int): Int {
        fun width(s: String) = measurer.measure(s, style, softWrap = false, maxLines = 1).size.width
        var line = ""
        var n = 1
        for (word in name.split(' ')) {
            if (width(word) > room) return Int.MAX_VALUE
            val longer = if (line.isEmpty()) word else "$line $word"
            if (width(longer) <= room) line = longer else { n++; line = word }
        }
        return n
    }
    Layout({
        Text(name, style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { types.forEach { TypeIcon(it) } }
    }) { (text, icons), k ->
        val marks = icons.measure(Constraints())
        val gap = if (types.isEmpty()) 0 else 6.dp.roundToPx()
        val room = (k.maxWidth - marks.width - gap).coerceAtLeast(0)
        val under = types.isNotEmpty() && text.maxIntrinsicWidth(Constraints.Infinity) > room && lines(room) > 2
        val word = text.measure(Constraints(maxWidth = if (under) k.maxWidth else room))
        if (under) {
            val y = word.height + 2.dp.roundToPx()
            layout(maxOf(word.width, marks.width), y + marks.height) { word.placeRelative(0, 0); marks.placeRelative(0, y) }
        } else {
            val h = maxOf(word.height, marks.height)
            layout(word.width + gap + marks.width, h) { word.placeRelative(0, (h - word.height) / 2); marks.placeRelative(word.width + gap, (h - marks.height) / 2) }
        }
    }
}

/** One of several possibilities and how much of the whole it is: its name, a 96dp bar and the percent, 32dp. */
@Composable
fun ShareRow(name: String, share: Float, percent: String, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(name, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    val value = MaterialTheme.pokiColors.value
    val track = MaterialTheme.pokiColors.track
    Canvas(Modifier.size(96.dp, BarHeight)) { drawValueBar(share, value, track) }
    Text(percent, Modifier.widthIn(min = 36.dp), style = MaterialTheme.pokiType.numberDense, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
}

/** How a hit ends, in words, after its 8dp square in the KO colour: "2HKO", "7.8% 2HKO", "Survives". [dense]: smaller, in a row of 40dp. */
@Composable
fun KoWord(word: String, band: KoBand, modifier: Modifier = Modifier, dense: Boolean = false) {
    val colour = MaterialTheme.scales.ko.getValue(band).band
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(if (dense) 4.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(colour))
        Text(word, style = MaterialTheme.pokiType.let { if (dense) it.caption.copy(fontWeight = FontWeight.SemiBold) else it.label }, maxLines = 1, softWrap = false)
    }
}

/**
 * One damage result (A9-12): the foe with its item, the range, the bar, how it ends and the HP it takes. With [onToggle] the row opens
 * [details] under it. [note] is a line under the row: why the number is what it is. [low] and [high] are fractions of max HP.
 */
@Composable
fun DamageRow(
    name: String, type: String, spriteId: String?, range: String, low: Float, high: Float, band: KoBand, word: String, hp: String, modifier: Modifier = Modifier,
    itemId: String? = null, itemMegaTypes: List<String>? = null, note: String? = null, open: Boolean = false, onToggle: (() -> Unit)? = null, details: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().heightIn(min = listRowHeight())
            .then(if (onToggle != null) Modifier.pixelClickable(role = Role.Button, onClick = onToggle).semantics { stateDescription = if (open) "Expanded" else "Collapsed" } else Modifier)
            .semantics(mergeDescendants = true) {}.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteSlot(spriteId, type, Dense.listSprite, contentDescription = null, itemId = itemId, itemMegaTypes = itemMegaTypes)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(range, style = t.numberDense, maxLines = 1, softWrap = false)
            }
            RollBar(low, high, MaterialTheme.scales.ko.getValue(band).band, height = 6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                KoWord(word, band)
                Text(hp, Modifier.weight(1f), style = t.caption, color = soft, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (onToggle != null) PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
            }
            if (note != null) Text(note, style = t.caption, color = soft)
            if (open) details?.invoke(this)
        }
    }
}

/**
 * One change, before and after (A9-21): what it touches, the old value, the new one and what it gains, then up to two lines why. With
 * [onChecked] the whole row ticks its box. [onReason] opens the reason through its own arrow.
 */
@Composable
fun ChangeRow(
    place: String, before: String, after: String, gain: String?, gainUp: Boolean?, modifier: Modifier = Modifier, reason: String? = null,
    checked: Boolean = false, onChecked: ((Boolean) -> Unit)? = null, reasonOpen: Boolean = false, onReason: (() -> Unit)? = null,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().heightIn(min = listRowHeight())
            .then(if (onChecked != null) Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onChecked) else Modifier).padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = if (onChecked != null) Alignment.Top else Alignment.CenterVertically,
    ) {
        if (onChecked != null) Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { PixelCheckbox(checked, null) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(place, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BeforeAfterLine(Modifier.weight(1f)) {
                    Text(before, style = t.cardTitle, fontWeight = FontWeight.Normal, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    PixelGlyph(Glyphs.arrowRight, tint = soft)
                    Text(after, style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (gain != null) ChangeNumber(gain, gainUp, style = t.label)
            }
            if (reason != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(reason, Modifier.weight(1f), style = t.caption, color = soft, maxLines = if (reasonOpen) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
                if (onReason != null) Box(
                    // Drawn as the arrow alone; its 48dp target reaches past the row's text.
                    Modifier.drawnSize(10.dp, 14.dp).size(48.dp).pixelClickable(role = Role.Button, onClick = onReason)
                        .semantics { contentDescription = "Why"; stateDescription = if (reasonOpen) "Expanded" else "Collapsed" },
                    contentAlignment = Alignment.Center,
                ) { PixelGlyph(if (reasonOpen) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft) }
            }
        }
    }
}

/** Three children: the old value, the arrow and the new value, [gap] apart, from the start of the line. When they do not fit, the shorter value stays whole and the longer one is cut. */
@Composable
fun BeforeAfterLine(modifier: Modifier = Modifier, gap: Dp = 8.dp, content: @Composable () -> Unit) = Layout(content, modifier) { m, k ->
    val space = gap.roundToPx()
    val arrow = m[1].measure(Constraints())
    val room = (k.maxWidth - arrow.width - 2 * space).coerceAtLeast(0)
    val old = m[0].maxIntrinsicWidth(Constraints.Infinity)
    val new = m[2].maxIntrinsicWidth(Constraints.Infinity)
    val oldRoom = when { old + new <= room -> old; old <= room / 2 -> old; new <= room / 2 -> room - new; else -> room / 2 }
    val a = m[0].measure(Constraints(maxWidth = oldRoom))
    val b = m[2].measure(Constraints(maxWidth = room - oldRoom))
    val h = maxOf(a.height, arrow.height, b.height)
    layout(k.maxWidth, h) {
        var x = 0
        for (p in listOf(a, arrow, b)) { p.placeRelative(x, (h - p.height) / 2); x += p.width + space }
    }
}

/** What a change replaces, in captions: the old in soft ink, the arrow, the new in 600. When there is no room the old one ends in "…" first. */
@Composable
fun OldToNew(old: String, new: String, modifier: Modifier = Modifier) = BoxWithConstraints(modifier) {
    val newMax = maxWidth * 0.6f // the new one takes what it needs up to here, the old one all the rest
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        val t = MaterialTheme.pokiType.caption
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Text(old, Modifier.weight(1f, fill = false), style = t, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PixelGlyph(Glyphs.arrowRight, tint = soft)
        Text(new, Modifier.widthIn(max = newMax), style = t, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One Pokémon of a ranking that opens its page: its [rank] in a 20dp column (null: none known), then the [DexRow] with its types and [value]. */
@Composable
fun RankedDexRow(
    rank: Int?, name: String, types: List<String>, spriteId: String?, value: String?, modifier: Modifier = Modifier, share: Boolean = false, onClick: (() -> Unit)? = null,
) = Column(modifier.fillMaxWidth()) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            rank?.toString().orEmpty(), Modifier.widthIn(min = 20.dp).clearAndSetSemantics {}, style = MaterialTheme.pokiType.label,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, softWrap = false,
        )
        DexRow(name, types, spriteId, Modifier.weight(1f), value = value, spokenValue = listOfNotNull(rank?.let { "rank $it" }, value.takeIf { share }).joinToString().ifEmpty { value }, share = share, onClick = onClick, divider = false)
    }
    PixelDivider()
}

/** The line under a shortened list that shows the rest ("Show more") or folds it again: 48dp, its words at the start, the arrow at the end. */
@Composable
fun FoldRow(text: String, open: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onToggle).semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" },
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
