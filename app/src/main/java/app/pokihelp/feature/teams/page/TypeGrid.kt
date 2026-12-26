package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.FitText

/**
 * A type tile's edge (B20, wave 3 item 12), the only colour on a tile: red when the type is a problem for the team ([OPEN]: on
 * Defense two or more are weak, on Offense nobody hits it hard), teal when the team is solid there ([SOLID]: two or more resist it,
 * or two or more hit it hard), else the quiet outline. No type colour competes with it.
 */
internal enum class TileEdge { OPEN, SOLID, PLAIN }

/** One tile of the 18-type grid: the type, its count and the word after it ("2 weak", "0 hit it"), its edge and what TalkBack reads. */
internal data class GridCell(val type: String, val count: Int, val word: String, val edge: TileEdge, val spoken: String)

/** A tile's narrowest width in dp: the type symbol, a type name and the count stay whole at 1.3x. */
private const val TILE_MIN = 96f

/** Tiles to a row: six where six tiles of [min] dp still fit, else three (the audit's 6 by 3 grid, turned on phones). */
internal fun typeGridColumns(width: Float, gap: Float, min: Float = TILE_MIN): Int = if ((width - gap * 5) / 6 >= min) 6 else 3

/** The rows above the grid (the open types, the gaps) show only up to this many; past it the grid's red tiles say which. */
internal const val SUMMARY_ROWS_MAX = 4

internal val CELL_GAP = 6.dp
private val CELL_PAD = 8.dp

private fun cardName(t: PokiTypography) = t.body.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.01).em)

/** "All types" and the tab's "?", which holds what the numbers and edges mean (wave 3 item 6: no legend paragraph on the page). */
@Composable
internal fun GridHeader(title: String, help: HelpTopic) = Row(
    Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
    HelpButton(help, boxed = false)
}

/** The edge's colour: error for open, the teal value colour for solid, else the quiet outline. */
@Composable
private fun edgeColour(edge: TileEdge): Color = when (edge) {
    TileEdge.OPEN -> MaterialTheme.colorScheme.error
    TileEdge.SOLID -> MaterialTheme.pokiColors.value
    TileEdge.PLAIN -> MaterialTheme.colorScheme.outlineVariant
}

/** The count's ink: the error ink when the tile is open, muted for a zero that is no problem (wave 3: zeros recede), else ink. */
@Composable
private fun countColour(cell: GridCell): Color = when {
    cell.edge == TileEdge.OPEN -> MaterialTheme.colorScheme.error
    cell.count == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onSurface
}

/** All 18 tiles, [typeGridColumns] to a row; each tile is at least 56dp tall on its own, never stretched to its neighbour. */
@Composable
internal fun TypeCountGrid(cells: List<GridCell>, onOpen: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val columns = typeGridColumns(maxWidth.value, CELL_GAP.value)
    Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        cells.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                row.forEach { cell -> TypeCountTile(cell, Modifier.weight(1f)) { onOpen(cell.type) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A cream tile: the symbol and name on top, the count big under them with its word; only the edge carries colour. */
@Composable
private fun TypeCountTile(cell: GridCell, modifier: Modifier, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    PixelSurface(
        modifier.clearAndSetSemantics { contentDescription = cell.spoken; role = Role.Button; onClick("Show the team") { onOpen(); true } },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, border = edgeColour(cell.edge), onClick = onOpen,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TypeIcon(cell.type, size = 20.dp)
                FitText(cell.type, t.caption, Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${cell.count}", style = t.numberMid, color = countColour(cell), maxLines = 1, softWrap = false)
                FitText(cell.word, t.caption, Modifier.weight(1f).padding(bottom = 2.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * A type the team should look at, as a full row above the grid (Defense's open types, Offense's gaps): symbol and name, then
 * [lead] in the error ink and [rest] muted, all on one line; the error edge says it is a problem.
 */
@Composable
internal fun ProblemTypeRow(type: String, lead: String, rest: String, spoken: String, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    PixelSurface(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick("Show the team") { onOpen(); true } },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, border = c.error, onClick = onOpen,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = CELL_PAD),
            horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeIcon(type, size = 24.dp)
            FitText(type, cardName(t), Modifier.weight(1f))
            Text(lead, style = t.body.copy(fontWeight = FontWeight.Bold), color = c.error, maxLines = 1, softWrap = false)
            if (rest.isNotEmpty()) FitText(rest, t.body, Modifier.weight(1.4f, fill = false), color = c.onSurfaceVariant)
        }
    }
}
