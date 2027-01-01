package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.ranked.OneLineText

/**
 * A type tile's edge (B20, wave 3 item 12), the only colour on a tile: red when the type is a problem for the team ([OPEN]: on
 * Defense the team is open to it, on Offense nobody hits it hard), teal when the team is solid there ([SOLID]: two or more resist it,
 * or two or more hit it hard), else the quiet outline. No type colour competes with it.
 */
internal enum class TileEdge { OPEN, SOLID, PLAIN }

/** One tile of the 18-type grid: the type, its count and the word after it ("2 weak", "0 hit it"), its edge and what TalkBack reads. */
internal data class GridCell(val type: String, val count: Int, val word: String, val edge: TileEdge, val spoken: String)

/** A tile's narrowest width in dp: the type symbol, a type name and the count stay whole at 1.3x. */
private const val TILE_MIN = 96f

/** Tiles to a row: six where six tiles of [min] dp still fit, else three (two with large text, where a name and its count need the room). */
internal fun typeGridColumns(width: Float, gap: Float, min: Float = TILE_MIN, large: Boolean = false): Int = if (large && width < min * 6) 2 else if ((width - gap * 5) / 6 >= min) 6 else 3

/** The types named beside the title: all of them up to this many, else two and "+N" for the rest, so the line above the tiles stays two lines on a phone. */
internal const val SUMMARY_ROWS_MAX = 4

internal fun typesNamed(types: List<String>): List<String> = if (types.size <= SUMMARY_ROWS_MAX) types else types.take(2)

private val CELL_GAP = 8.dp

/** The edge's colour: error for open, the teal value colour for solid, else the quiet outline. */
@Composable
private fun edgeColour(edge: TileEdge): Color = when (edge) {
    TileEdge.OPEN -> MaterialTheme.colorScheme.error
    TileEdge.SOLID -> MaterialTheme.pokiColors.value
    TileEdge.PLAIN -> MaterialTheme.colorScheme.outlineVariant
}

/** T4 and T5's first line: [title], the [types] it is about ("+N" for those after the first few), the badge and the tab's "?". */
@Composable
internal fun TypeHeadRow(title: String, types: List<String>, word: String, tone: StatusTone, help: HelpTopic) = Row(
    Modifier.fillMaxWidth().padding(top = Spacing.sm, bottom = Spacing.xs).heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
        val named = typesNamed(types)
        named.forEach { TypeChip(it) }
        val rest = types.drop(named.size)
        if (rest.isNotEmpty()) Text("+${rest.size}", Modifier.clearAndSetSemantics { contentDescription = "and ${nameList(rest)}" }, style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    StatusBadge(word, tone)
    HelpButton(help, Modifier.offset(x = Spacing.md), boxed = false)
}

/** A tab's one line of advice under its first line; nothing when there is none. */
@Composable
internal fun AdviceLine(text: String?, modifier: Modifier = Modifier) {
    if (text != null) Text(text, modifier.fillMaxWidth().padding(bottom = Spacing.sm), style = MaterialTheme.pokiType.body)
}

/** All 18 tiles, [typeGridColumns] to a row. */
@Composable
internal fun TypeCountGrid(cells: List<GridCell>, onOpen: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val columns = typeGridColumns(maxWidth.value, CELL_GAP.value, large = isLargeText())
    Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        cells.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                row.forEach { cell -> TypeCountTile(cell, Modifier.weight(1f)) { onOpen(cell.type) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The symbol, the name over how many of the six, and the mark; only the edge and the mark carry colour. Drawn 40dp high in a 48dp target. */
@Composable
private fun TypeCountTile(cell: GridCell, modifier: Modifier, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val problem = cell.edge == TileEdge.OPEN
    Box(
        modifier.drawnHeight(40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)).heightIn(min = 48.dp).clearAndSetSemantics { contentDescription = cell.spoken; role = Role.Button; onClick("Show the team") { onOpen(); true } }
            .pixelClickable(onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).pixelSurface(PixelShapes.c4, if (problem) MaterialTheme.pokiColors.raisedFill else MaterialTheme.colorScheme.background, if (problem) edgeColour(cell.edge) else MaterialTheme.colorScheme.outlineVariant).padding(horizontal = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeIcon(cell.type, size = 16.dp)
            Column(Modifier.weight(1f)) {
                FitText(cell.type, t.caption.copy(fontWeight = if (problem) FontWeight.SemiBold else FontWeight.Normal, color = if (problem) MaterialTheme.colorScheme.onSurface else soft))
                OneLineText(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("${cell.count}") }; withStyle(SpanStyle(color = soft)) { append(" ${cell.word}") } }, style = t.caption)
            }
            when (cell.edge) {
                TileEdge.OPEN -> PixelGlyph(Glyphs.problem, height = 9.dp, tint = MaterialTheme.colorScheme.error)
                TileEdge.SOLID -> PixelGlyph(Glyphs.check, height = 9.dp, tint = MaterialTheme.pokiColors.value)
                TileEdge.PLAIN -> {}
            }
        }
    }
}
