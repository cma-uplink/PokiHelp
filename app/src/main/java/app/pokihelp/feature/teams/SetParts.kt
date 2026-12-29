package app.pokihelp.feature.teams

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
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.BarSegment
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.ReorderColumn
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.tracker.ATK
import app.pokihelp.feature.tracker.SPE
import kotlinx.coroutines.flow.toList

/** One part of a set's editor: its label (with [trailing] at the end), then the control, 12 above and below, and the divider under it. */
@Composable
internal fun SetSection(title: String, modifier: Modifier = Modifier, divider: Boolean = true, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().padding(vertical = Rhythm.block)) {
        SectionLabel(title, trailing = trailing)
        content()
    }
    if (divider) PixelDivider()
}

/** The heads over [SetMoveRows]: BP and Acc, clear of the grips. */
@Composable
internal fun SetMoveHeads() = MoveListHeader(Modifier.width(IntrinsicSize.Max).padding(end = GRIP_ROOM), columns = 2)

/** The set's moves, 48 each, with a grip: a long press drags a row to another place (TalkBack: Move up / Move down). Empty places follow. */
@Composable
internal fun SetMoveRows(data: GameData, moves: List<String?>, onMove: (index: Int) -> Unit, onOrder: (from: Int, to: Int) -> Unit) = Column {
    val chosen = moves.indices.filter { i -> moves[i]?.let(data.movesById::get) != null }
    ReorderColumn(chosen.map { moves[it]!! }, { from, to -> onOrder(chosen[from], chosen[to]) }, { id -> data.movesById[id]?.name ?: id }) { id, rowModifier, _ ->
        val m = data.movesById.getValue(id)
        Box(contentAlignment = Alignment.CenterEnd) {
            MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, rowModifier, onClick = { onMove(moves.indexOf(id)) }, iconTips = false, columns = 2, typeSize = Sprites.inline, endRoom = GRIP_ROOM)
            PixelGlyph(Glyphs.grip, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val empty = moves.indices.filter { it !in chosen }
    if (chosen.isNotEmpty() && empty.isNotEmpty()) PixelDivider()
    Column(Modifier.padding(top = if (empty.isEmpty()) 0.dp else Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        empty.forEach { i -> SelectRow("Move ${i + 1}", "Add a move", { onMove(i) }, labelShown = false, empty = true) }
    }
}

/** The grip (12dp) and the room before it. */
private val GRIP_ROOM = 28.dp

/** "66/66 SP". */
internal fun spOfTotal(sp: Stats, max: Int): String = "${sp.total}/$max SP"

/** Which stats stand beside each other: the bulk and Speed at the left with their special ones at the right. */
private val STAT_PAIRS = listOf(Stat.HP to Stat.SPA, Stat.ATK to Stat.SPD, Stat.DEF to Stat.SPE)

/**
 * The six stats in two columns, 48 each: name, base stat, the Stat Points spent, the level-50 value (green when the nature raises it, red
 * when it lowers it) and a bar of the base part and the points. A tap opens that stat's slider in place under its row.
 */
@Composable
internal fun StatPointsGrid(species: Species, sp: Stats, nature: Nature, maxPerStat: Int, onSp: (Stat, Int) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf<Stat?>(null) }
    val now = statsAt50(species.baseStats, sp, nature.plus, nature.minus, maxPerStat)
    val withSp = statsAt50(species.baseStats, sp, null, null, maxPerStat)
    val zero = statsAt50(species.baseStats)
    Column(modifier.fillMaxWidth()) {
        STAT_PAIRS.forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                pair.toList().forEach { s ->
                    StatPointsCell(s, species.baseStats[s], sp[s], now[s], withSp[s], zero[s], nature, open == s, Modifier.weight(1f)) { open = if (open == s) null else s }
                }
            }
            pair.toList().firstOrNull { it == open }?.let { s -> SpSlider(s.short, sp[s], { onSp(s, it) }, Modifier.heightIn(min = 48.dp), max = maxPerStat) }
        }
    }
}

@Composable
private fun StatPointsCell(s: Stat, base: Int, points: Int, now: Int, withSp: Int, zero: Int, nature: Nature, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val colour = when (s) { nature.plus -> MaterialTheme.pokiColors.success; nature.minus -> MaterialTheme.colorScheme.error; else -> Color.Unspecified }
    val spoken = "${s.short}, base $base, $points Stat Points, $now at level 50" + when (s) { nature.plus -> ", raised by the nature"; nature.minus -> ", lowered by the nature"; else -> "" }
    Column(
        modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Close the slider" else "Change its Stat Points", onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; stateDescription = if (open) "Open" else "Closed" },
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(s.short, style = t.label, maxLines = 1, softWrap = false)
            Text("$base", Modifier.weight(1f), style = t.caption, color = soft, maxLines = 1, softWrap = false)
            if (points > 0) Text("+$points", style = t.caption, color = soft, maxLines = 1, softWrap = false)
            Text("$now", Modifier.widthIn(min = 28.dp), style = t.numberDense, fontWeight = FontWeight.SemiBold, color = colour, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
        }
        fun part(v: Int) = (v.toFloat() / FULL_STAT_AT_50).coerceIn(0f, 1f)
        StatBar(listOf(BarSegment(BarSegmentKind.BASE, 0f, part(minOf(zero, now))), BarSegment(BarSegmentKind.SP, part(minOf(zero, now)), part(maxOf(now, minOf(zero, now))))), height = 4.dp)
    }
}

/** The level-50 value that fills a bar; the few above it are full too. */
private const val FULL_STAT_AT_50 = 220
