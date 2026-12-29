package app.pokihelp.feature.teams

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.TYPE_ICON_32
import app.pokihelp.core.designsystem.components.BarSegment
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.ReorderColumn
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.sectionLineHeight
import app.pokihelp.core.designsystem.components.tightNumberCell
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.statsAt50

/**
 * One part of a set's editor: its label (with [trailing] at the end), then the control, 12 above and below, and the divider under it.
 * [tight]: the slot editor packs them closer, 8 above and 10 below with a 20dp label line.
 */
@Composable
internal fun SetSection(title: String, modifier: Modifier = Modifier, divider: Boolean = true, tight: Boolean = false, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().padding(top = if (tight) 8.dp else Rhythm.block, bottom = if (tight) 10.dp else Rhythm.block)) {
        SectionLabel(title, line = if (tight) 20.dp else sectionLineHeight(), trailing = trailing)
        content()
    }
    if (divider) PixelDivider()
}

/** The heads over [SetMoveRows]: BP and Acc, clear of the grips. */
@Composable
internal fun SetMoveHeads() = MoveListHeader(Modifier.width(IntrinsicSize.Max).padding(end = GRIP_ROOM), columns = 2)

/** The heads over [SetMoveRows] with locks: BP, Acc and Lock (at large text the padlocks speak for themselves), each over its column. */
@Composable
internal fun SetMoveLockHeads() {
    val t = MaterialTheme.pokiType.caption
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.padding(end = 20.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        @Composable fun head(text: String, width: Dp, align: TextAlign) = Text(text, Modifier.width(width), style = t, color = soft, textAlign = align, maxLines = 1, softWrap = false)
        head("BP", tightNumberCell(), TextAlign.End)
        head("Acc", tightNumberCell(), TextAlign.End)
        head(if (isLargeText()) "" else "Lock", LOCK_CELL, TextAlign.Center)
    }
}

/** The set's moves, 48 each, with a grip: a long press drags a row to another place (TalkBack: Move up / Move down). Empty places follow.
 * With [onLock] every row is the slot editor's own and has its padlock: [locked] places are left alone by Fit team, Autofill and the tips.
 * [under]: what stands under the move of a place (a rule it breaks). */
@Composable
internal fun SetMoveRows(
    data: GameData, moves: List<String?>, onMove: (index: Int) -> Unit, onOrder: (from: Int, to: Int) -> Unit,
    locked: Set<Int> = emptySet(), onLock: ((index: Int, lock: Boolean) -> Unit)? = null, under: @Composable (index: Int) -> Unit = {},
) = Column {
    val tight = onLock != null
    val chosen = moves.indices.filter { i -> moves[i]?.let(data.movesById::get) != null }
    ReorderColumn(chosen.map { moves[it]!! }, { from, to -> onOrder(chosen[from], chosen[to]) }, { id -> data.movesById[id]?.name ?: id }) { id, rowModifier, _ ->
        val m = data.movesById.getValue(id)
        val i = moves.indexOf(id)
        Column {
            Box(contentAlignment = Alignment.CenterEnd) {
                MoveRow(
                    m.name, m.type, m.category, m.power, m.accuracy, m.pp, rowModifier, onClick = { onMove(moves.indexOf(id)) }, iconTips = false, columns = 2, typeSize = TYPE_ICON_32,
                    endRoom = if (tight) LOCK_ROOM else GRIP_ROOM, tight = tight,
                )
                if (onLock != null) MoveLock(i in locked, m.name, { onLock(moves.indexOf(id), it) }, Modifier.padding(end = LOCK_END))
                PixelGlyph(Glyphs.grip, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (i >= 0) under(i)
        }
    }
    val empty = moves.indices.filter { it !in chosen }
    if (!tight && chosen.isNotEmpty() && empty.isNotEmpty()) PixelDivider()
    if (tight) {
        empty.forEach { i -> SelectRow("Move ${i + 1}", "Add a move", { onMove(i) }, Modifier.padding(vertical = 4.dp), empty = true); under(i) }
        return@Column
    }
    Column(Modifier.padding(top = if (empty.isEmpty()) 0.dp else Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        empty.forEach { i -> SelectRow("Move ${i + 1}", "Add a move", { onMove(i) }, labelShown = false, empty = true) }
    }
}

/** The grip (12dp) and the room before it. */
private val GRIP_ROOM = 28.dp

/** The padlock's column, and with the grip and the gaps the room both take after the numbers. */
private val LOCK_CELL = 28.dp
private val LOCK_ROOM = LOCK_CELL + 28.dp

/** The padlock's 48dp target ends here before the row's end, so its middle is its column's. */
private val LOCK_END = 10.dp

/** What the lock does, said aloud with the move's name: Fit team, Autofill and the tips leave a locked move where it is. */
internal fun lockSpoken(moveName: String): String = "Lock $moveName: it always stays on this set"

/** The padlock beside a move: shut in ink, open in soft ink, in a 48dp target. */
@Composable
private fun MoveLock(locked: Boolean, moveName: String, onToggle: (Boolean) -> Unit, modifier: Modifier) {
    val fire = rememberFeedback()
    Box(
        modifier.drawnHeight(47.dp).size(48.dp).toggleable(locked, role = Role.Checkbox) { fire(Feedback.Tap); onToggle(it) }.semantics { contentDescription = lockSpoken(moveName) },
        contentAlignment = Alignment.Center,
    ) { PixelGlyph(if (locked) Glyphs.lock else Glyphs.unlock, tint = if (locked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** "66/66 SP". */
internal fun spOfTotal(sp: Stats, max: Int): String = "${sp.total}/$max SP"

/** Which stats stand beside each other: the bulk and Speed at the left with their special ones at the right. */
private val STAT_PAIRS = listOf(Stat.HP to Stat.SPA, Stat.ATK to Stat.SPD, Stat.DEF to Stat.SPE)

/**
 * The six stats in two columns, 48 each: name, base stat, the Stat Points spent, the level-50 value (green when the nature raises it, red
 * when it lowers it) and a bar of the base part and the points. A tap opens that stat's slider in place under its row.
 * [canRaise] given: the slot editor's grid, 44 each, the open stat's name in ink, and − and + beside its slider (+ is dimmed when it is false).
 */
@Composable
internal fun StatPointsGrid(species: Species, sp: Stats, nature: Nature, maxPerStat: Int, onSp: (Stat, Int) -> Unit, modifier: Modifier = Modifier, canRaise: Boolean? = null, startOpen: Stat? = null) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val now = statsAt50(species.baseStats, sp, nature.plus, nature.minus, maxPerStat)
    val withSp = statsAt50(species.baseStats, sp, null, null, maxPerStat)
    val zero = statsAt50(species.baseStats)
    Column(modifier.fillMaxWidth()) {
        STAT_PAIRS.forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                pair.toList().forEach { s ->
                    StatPointsCell(s, species.baseStats[s], sp[s], now[s], withSp[s], zero[s], nature, open == s, canRaise != null, Modifier.weight(1f)) { open = if (open == s) null else s }
                }
            }
            pair.toList().firstOrNull { it == open }?.let { s ->
                if (canRaise != null) SpSlider(s.short, sp[s], { onSp(s, it) }, Modifier.padding(top = 2.dp, bottom = 6.dp).reachStart(12.dp), max = maxPerStat, compact = true, canRaise = canRaise)
                else SpSlider(s.short, sp[s], { onSp(s, it) }, Modifier.heightIn(min = 48.dp), max = maxPerStat)
            }
        }
    }
}

@Composable
private fun StatPointsCell(s: Stat, base: Int, points: Int, now: Int, withSp: Int, zero: Int, nature: Nature, open: Boolean, tight: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val colour = when (s) { nature.plus -> MaterialTheme.pokiColors.success; nature.minus -> MaterialTheme.colorScheme.error; else -> Color.Unspecified }
    val spoken = "${s.short}, base $base, $points Stat Points, $now at level 50" + when (s) { nature.plus -> ", raised by the nature"; nature.minus -> ", lowered by the nature"; else -> "" }
    Column(
        modifier.heightIn(min = if (tight && isLargeText()) 52.dp else 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Close the slider" else "Change its Stat Points", onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; stateDescription = if (open) "Open" else "Closed" },
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (open && tight) Box(Modifier.background(MaterialTheme.selection.fill, PixelShapes.c2)) {
                Text(s.short, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = t.label, color = MaterialTheme.selection.content, maxLines = 1, softWrap = false)
                SelectedNotch(MaterialTheme.selection.notch)
            } else Text(s.short, style = t.label, maxLines = 1, softWrap = false)
            Text("$base", Modifier.weight(1f), style = t.caption, color = soft, maxLines = 1, softWrap = false)
            if (points > 0) Text("+$points", style = t.caption, color = soft, maxLines = 1, softWrap = false)
            Text("$now", Modifier.widthIn(min = 28.dp), style = t.numberDense, fontWeight = FontWeight.SemiBold, color = colour, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        }
        fun part(v: Int) = (v.toFloat() / FULL_STAT_AT_50).coerceIn(0f, 1f)
        StatBar(listOf(BarSegment(BarSegmentKind.BASE, 0f, part(minOf(zero, now))), BarSegment(BarSegmentKind.SP, part(minOf(zero, now)), part(maxOf(now, minOf(zero, now))))), height = 4.dp)
    }
}

/** Starts [room] further left than its place, into the page's own padding, as wide as before plus that. */
private fun Modifier.reachStart(room: Dp) = layout { m, k ->
    val out = room.roundToPx()
    val p = m.measure(k.copy(minWidth = k.maxWidth + out, maxWidth = k.maxWidth + out))
    layout(k.maxWidth, p.height) { p.placeRelative(-out, 0) }
}

/** The level-50 value that fills a bar; the few above it are full too. */
private const val FULL_STAT_AT_50 = 220
