package app.pokihelp.feature.speed

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.displayName
import kotlin.math.abs

/** The number columns at normal and at large text, in dp. */
private const val COL = 32f
private const val COL_LARGE = 44f

/** Columns of a table: the three benchmarks (one total for BST) and "You" while something is pinned. */
internal data class TierColumns(val labels: List<String>, val you: Boolean, val width: Dp, val youWidth: Dp, val twoLines: Boolean)

/** "You" grows only when a difference needs more than four characters ("+1014"). */
@Composable
internal fun tierColumns(kind: StatKind, pinned: Boolean, youChars: Int): TierColumns {
    val large = isLargeText()
    val w = if (large) COL_LARGE else COL
    return TierColumns(
        if (kind == StatKind.BST) listOf("Total") else listOf("0 SP", "32 SP", "Max"), pinned, w.dp, (w + (youChars - 4) * w / 4).dp,
        // With large text, or on a narrow phone, the name gets a line of its own.
        twoLines = kind != StatKind.BST && (large || LocalNarrowWindow.current),
    )
}

/** The Modifiers row's summary: "Rain · Tailwind · Scarf · +1", or "None". Only what counts for every row: the pin's own stand under Adjust. */
internal fun modifierSummary(i: SpeedInputs): String {
    val parts = buildList {
        if (i.weather != Weather.NONE) add(weatherLabel(i.weather))
        if (i.electric) add("Electric Terrain")
        if (i.teamMode && i.myTailwind != i.tailwind) {
            if (i.myTailwind) add("My Tailwind")
            if (i.tailwind) add("Their Tailwind")
        } else if (i.tailwind) add("Tailwind")
        if (i.trickRoom) add("Trick Room")
        addAll(modParts(i.everyone))
    }
    return if (parts.isEmpty()) "None" else parts.joinToString(" · ")
}

private fun modParts(m: SpeedMods): List<String> = listOfNotNull("Scarf".takeIf { m.scarf }, "Para".takeIf { m.paralyzed }, stageText(m.stage).takeIf { m.stage != 0 })

private fun stageText(st: Int) = if (st > 0) "+$st" else "$st"

internal fun weatherLabel(w: Weather) = w.name.lowercase().replaceFirstChar { it.uppercase() }

/** What narrows or turns the table, beside "Level 50" (the base stat total has no level): "Dragon", "Slowest first". */
internal fun tableNote(i: SpeedInputs): String = (listOfNotNull("Level 50".takeIf { i.kind != StatKind.BST }) + i.types + listOfNotNull(orderNote(i))).joinToString(" · ")

private fun orderNote(i: SpeedInputs): String? = when {
    i.kind == StatKind.SPE && i.trickRoom -> "Slowest first"
    i.lowestFirst -> "Lowest first"
    else -> null
}

/** Summary of the pinned config, so the compared number is never ambiguous: "Garchomp · 32 SP · +10% · Scarf → 253". */
internal fun pinSummary(name: String, kind: StatKind, pin: PinConfig, value: Int, rush: Weather? = null): String =
    (listOf(name) + pinConfigParts(kind, pin, rush)).joinToString(" · ") + " → $value"

/** "32 SP", "+10%", stage, "Scarf", "Para", "Rain x2": the pin's set-up without its name. */
internal fun pinConfigParts(kind: StatKind, pin: PinConfig, rush: Weather? = null): List<String> {
    val m = pin.mods
    return buildList {
        if (kind != StatKind.BST) add("${pin.spFor(kind)} SP")
        val nature = pin.natureFor(kind)
        if (kind.hasNature && nature != SpeedNature.NEUTRAL) add(nature.label)
        if (kind == StatKind.SPE) {
            if (m.stage != 0) add(if (m.stage > 0) "+${m.stage}" else "${m.stage}")
            if (m.scarf) add("Scarf")
            if (m.paralyzed) add("Para")
            if (rush != null) add("${weatherLabel(rush)} x2")
        }
    }
}

/** "x2" beside a Pokémon the weather or the terrain doubles. */
private const val BOOST = "x2"

/** Two-line rows: the rank, the sprite and the gaps round them. The numbers, and the heads over them, start after these. */
private val RANK_LARGE = 32.dp
private val SPRITE_LARGE = 32.dp
private val GAP_LARGE = 10.dp

/** The column heads. With "You" the whole line is one target: a tap compares with 32 SP and back. */
@Composable
internal fun TierHead(i: SpeedInputs, cols: TierColumns, onVersus32: () -> Unit) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).then(
        if (!cols.you) Modifier.padding(horizontal = screenPadding()).heightIn(min = if (cols.twoLines) 28.dp else 24.dp)
        else Modifier.pixelClickable(role = Role.Button, onClickLabel = if (i.versus32) "Compare with Max" else "Compare with 32 SP", onClick = onVersus32)
            .semantics(mergeDescendants = true) { contentDescription = "You, compared with " + if (i.versus32) "32 SP" else "Max" }
            .padding(horizontal = screenPadding()).heightIn(min = 48.dp),
    ),
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val heads: @Composable () -> Unit = { TierHeadCells(i, cols) }
    val note: @Composable (Modifier) -> Unit = { Text(tableNote(i), it, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (cols.twoLines) Column(Modifier.fillMaxWidth()) {
        // "Level 50" fits beside the heads; a longer note goes over them.
        val beside = tableNote(i).length <= NOTE_BESIDE
        if (!beside) note(Modifier)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(RANK_LARGE + GAP_LARGE + SPRITE_LARGE + GAP_LARGE)) { if (beside) note(Modifier) }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) { heads() }
        }
    } else {
        note(Modifier.weight(1f))
        heads()
    }
}

private const val NOTE_BESIDE = 8

@Composable
private fun TierHeadCells(i: SpeedInputs, cols: TierColumns) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    cols.labels.forEach { Text(it, Modifier.width(cols.width).clearAndSetSemantics {}, style = t.caption, color = soft, textAlign = TextAlign.End, maxLines = 1, softWrap = false) }
    if (cols.you) Text(
        "You", Modifier.width(cols.youWidth).clearAndSetSemantics {},
        style = t.caption, color = soft, textDecoration = TextDecoration.Underline.takeIf { i.versus32 }, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
    )
}

/** One Pokémon: rank, sprite, name, its benchmarks and the pin's difference. The pinned one stands on container mid. Tap opens it, a long press pins it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TierRow(e: SpeedTier, cols: TierColumns, pinned: Boolean, boosted: Boolean, onOpen: (String) -> Unit, onPin: (String) -> Unit) {
    val s = e.row.species
    val name = displayName(s)
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val pad = screenPadding()
    val spoken = "Rank ${e.rank}. " + tierSpoken(e, boosted) + when {
        pinned -> " Pinned."
        e.vsPinned != null && e.diff != null -> " " + diffSpoken(e.diff, e.vsPinned, e.row.kind, e.tie)
        else -> ""
    }
    val cells: @Composable RowScope.() -> Unit = {
        val b = e.row.shown
        val values = if (cols.labels.size == 1) listOf(b.max) else listOf(b.zero, b.n32, b.max)
        values.forEachIndexed { i, v -> Cell("$v", cols.width, if (i == 0 && values.size > 1) c.onSurfaceVariant else c.onSurface, bold = i == values.lastIndex) }
        if (cols.you) YouCell(e, pinned, cols.youWidth)
    }
    Row(
        Modifier.padding(horizontal = pad - BLEED).fillMaxWidth()
            .then(if (pinned) Modifier.background(c.surfaceContainer).rowLine(c.outlineVariant) else Modifier)
            .combinedClickable(role = Role.Button, onClickLabel = "Open $name", onLongClickLabel = "Compare as You", onLongClick = { onPin(s.id) }, onClick = { onOpen(s.id) })
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(horizontal = BLEED).then(if (pinned) Modifier else Modifier.rowLine(c.outlineVariant)).padding(bottom = 1.dp)
            .heightIn(min = if (cols.twoLines) 55.dp else 47.dp),
        horizontalArrangement = Arrangement.spacedBy(if (cols.twoLines) GAP_LARGE else 6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${e.rank}", Modifier.widthIn(min = if (cols.twoLines) RANK_LARGE else 20.dp), style = t.numberDense, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        SpriteSlot(s.spriteId, s.types.first(), if (cols.twoLines) SPRITE_LARGE else 28.dp, contentDescription = null, peekable = false) // long press: Compare as You
        if (cols.twoLines) Column(Modifier.weight(1f)) {
            NameWithBoost(name, boosted, t.cardTitle, Modifier)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, content = cells)
        } else {
            NameWithBoost(name, boosted, t.label, Modifier.weight(1f))
            cells()
        }
    }
}

@Composable
private fun NameWithBoost(name: String, boosted: Boolean, style: TextStyle, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
    // One line; a longer name keeps its start and its form ("Mega C…izard X").
    Text(name, Modifier.weight(1f, fill = false), style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.MiddleEllipsis)
    if (boosted) MiniTag(BOOST, dense = true)
}

@Composable
private fun Cell(text: String, width: Dp, colour: Color, bold: Boolean = false) = Text(
    text, Modifier.width(width), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold.takeIf { bold }, color = colour, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
)

/** "−31" red, "+2" green, "=" and the pin's own "–" soft. In Trick Room the slower one moves first, so a minus is green. */
@Composable
private fun YouCell(e: SpeedTier, pinned: Boolean, width: Dp) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val diff = e.diff ?: return
    val good = if (diff == 0) null else (diff > 0) != e.reversed
    val text = when { pinned -> "–"; diff == 0 -> "="; else -> signedDiff(diff).replace('-', '\u2212') }
    Cell(text, width, if (pinned || good == null) soft else statusInk(if (good) StatusTone.GOOD else StatusTone.BAD), bold = !pinned && good != null)
}

/** How far the pinned row's ground reaches past the list on each side. */
private val BLEED = 8.dp

/** What TalkBack reads for a row: name, types, every benchmark (hidden columns too) and, when modified, the unmodified value. */
internal fun tierSpoken(e: SpeedTier, boosted: Boolean): String {
    val r = e.row
    val values = r.labels.zip(r.shownValues).joinToString(", ") { (l, v) -> "$l $v" }
    val base = if (r.shown != r.raw) " Unmodified ${r.rawValues.last()}." else ""
    val mark = if (boosted) " Doubled by its weather ability." else ""
    return "${displayName(r.species)}, ${r.species.types.joinToString(" and ")}. ${r.kind.label}: $values.$mark$base"
}

/**
 * Characters the You column reserves: the widest difference shown, at least 4 ("+120" / "-210"), so a pin with ordinary values
 * never changes the columns and a "+1014" is never clipped.
 */
internal fun diffChars(entries: List<SpeedTier>): Int =
    maxOf(4, entries.maxOfOrNull { e -> e.diff?.let { signedDiff(it).length } ?: 0 } ?: 0)

/** "+12" / "-5" for the You column. */
internal fun signedDiff(d: Int) = if (d > 0) "+$d" else "$d"

/** What TalkBack reads for the You column, e.g. "Yours is 12 faster, you move first." [tie] is "Max 169" when one benchmark ties. */
internal fun diffSpoken(diff: Int, order: Order, kind: StatKind, tie: String?): String = when {
    order == Order.TIE -> "Ties yours" + (tie?.let { " at $it" } ?: "") + "."
    kind == StatKind.SPE -> "Yours is ${abs(diff)} ${if (diff > 0) "faster" else "slower"}, you move ${if (order == Order.FIRST) "first" else "after"}."
    else -> "Yours is ${abs(diff)} ${if (diff > 0) "higher" else "lower"}."
}

/** One team member against the foe: its Speed from its own build and who moves first. */
@Composable
internal fun TeamSpeedLine(r: TeamSpeedRow, onOpen: (String) -> Unit) {
    val s = r.species
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open ${displayName(s)}") { onOpen(s.id) }
                .clearAndSetSemantics { contentDescription = teamRowSpoken(r) },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(s.spriteId, s.types.first(), 32.dp, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(displayName(s), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${r.sp} SP" + if (r.scarf) " · Choice Scarf" else "", style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${r.speed}", Modifier.widthIn(min = 40.dp), style = t.numberMid, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
            r.order?.let { VerdictWord(it) }
        }
        PixelDivider()
    }
}

/** "✓ First", "▲ After" or "= Tie", in a column of its own. */
@Composable
private fun VerdictWord(o: Order) = Row(Modifier.widthIn(min = 84.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    val tone = when (o) { Order.FIRST -> StatusTone.GOOD; Order.LAST -> StatusTone.BAD; Order.TIE -> StatusTone.NEUTRAL }
    val ink = if (o == Order.TIE) MaterialTheme.colorScheme.onSurfaceVariant else statusInk(tone)
    PixelGlyph(when (o) { Order.FIRST -> Glyphs.check; Order.LAST -> Glyphs.problem; Order.TIE -> Glyphs.equal }, height = 10.dp, tint = ink)
    PixelText(shortVerdict(o), style = MaterialTheme.pokiType.label, color = ink)
}

/** A 1dp line along the bottom edge of a row. */
internal fun Modifier.rowLine(color: Color): Modifier = drawBehind {
    drawRect(color, topLeft = Offset(0f, size.height - 1.dp.toPx()), size = Size(size.width, 1.dp.toPx()))
}
