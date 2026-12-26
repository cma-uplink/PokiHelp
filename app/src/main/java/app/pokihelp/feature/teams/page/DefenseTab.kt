package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.feature.calc.FitText
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.domain.ALL_TYPES
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.weakness.exposureTone
import app.pokihelp.feature.teams.weakness.timesText

/** A type tile's edge (B20): red when two or more are weak, teal when two or more resist (and fewer than two are weak), else plain. */
internal enum class TileEdge { WEAK, RESISTED, PLAIN }

internal fun tileEdge(tile: DefenseTile): TileEdge = when {
    tile.counts.weak >= 2 -> TileEdge.WEAK
    tile.resists >= 2 -> TileEdge.RESISTED
    else -> TileEdge.PLAIN
}

/** The grid's legend, in words (A3): what the number and the two edges mean. */
internal const val DEFENSE_LEGEND = "Number: how many are weak. Red edge: 2 or more weak. Teal edge: 2 or more resist."

/** The grid's tiles in type order, so a type is always in the same place. */
internal fun gridTiles(part: DefensePart): List<DefenseTile> = ALL_TYPES.mapNotNull { t -> part.types.firstOrNull { it.type == t } }

/** A tile's narrowest width in dp: the type symbol, a type name and the count stay whole at 1.3x. */
private const val TILE_MIN = 96f

/** Tiles to a row: six where six tiles of [min] dp still fit, else three (the audit's 6 by 3 grid, turned on phones). */
internal fun typeGridColumns(width: Float, gap: Float, min: Float = TILE_MIN): Int = if ((width - gap * 5) / 6 >= min) 6 else 3

/** One opened tile's members in three groups, weak first, each with its members; an empty group is left out. */
internal fun exposureGroups(tile: DefenseTile): List<Pair<String, List<Exposure>>> = listOf(
    "Weak" to tile.hits.filter { it.multiplier > 1.0 },
    "Neutral" to tile.hits.filter { it.multiplier == 1.0 },
    "Resist" to tile.hits.filter { it.multiplier < 1.0 },
).filter { it.second.isNotEmpty() }

/**
 * The open types first, each a full row (B20 keeps them above), then all 18 types as a grid of tiles: the type symbol, its name and
 * how many are weak, the edge saying a shared weakness (red) or a shared resist (teal); the legend says so in words. A row or a tile
 * opens a sheet with who is weak, neutral or resists; from there the weakness screen has fixes and who walls it.
 */
@Composable
internal fun DefenseTab(part: DefensePart, updating: Boolean, onOpenWeakness: (type: String) -> Unit) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    if (part.filled == 0) {
        Muted("Add Pokémon to see which types your team is open to.")
        return
    }
    UpdatingText(updating)
    val open = part.open
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(if (open.isEmpty()) "No shared weak spot" else "Open to", Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
        StatusBadge(defenseWord(open.size), if (open.isEmpty()) StatusTone.GOOD else if (open.size >= 3) StatusTone.BAD else StatusTone.WARN)
    }
    if (open.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        open.forEach { tile -> OpenRow(tile) { opened = tile.type } }
    }
    Text("All types", Modifier.padding(top = 8.dp).semantics { heading() }, style = t.cardTitle)
    Muted(DEFENSE_LEGEND)
    TypeGrid(gridTiles(part)) { opened = it.type }
    if (part.noAbility.isNotEmpty()) NoteRow("${nameList(part.noAbility)}: no ability chosen yet, so only types are counted.")
    Muted("Open: two or more are weak and fewer resist. Abilities and held items count.")

    part.types.firstOrNull { it.type == opened }?.let { tile ->
        TypeSheet(tile.type, "${tile.type} attacks", { opened = null }) {
            Text("${defenseCounts(tile)}. ${coveredBy(tile)}", style = MaterialTheme.pokiType.body)
            exposureGroups(tile).forEach { (title, hits) ->
                Text("$title (${hits.size})", Modifier.padding(top = 4.dp).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
                Column {
                    hits.forEach { h ->
                        val word = exposureWord(h.multiplier)
                        ExposureRow(h.form, h.note, h.multiplier, exposureTone(h.multiplier), listOfNotNull(displayName(h.form), "${timesText(h.multiplier).drop(1)} times damage", word, h.note).joinToString(", "), LocalSlotShiny.current(h.slot))
                    }
                }
            }
            PixelButton("Find fixes", { opened = null; onOpenWeakness(tile.type) }, Modifier.fillMaxWidth().padding(top = 12.dp), style = PixelButtonStyle.Secondary, icon = PixelIcons.search, shorter = listOf("Fixes"), spokenText = "Fixes for ${tile.type}")
        }
    }
}

private val CELL_GAP = 6.dp
private val CELL_PAD = 8.dp

private fun cardName(t: PokiTypography) = t.body.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.01).em)

/** An open row's counts in words: "2 weak", "3 neutral", "1 resist". */
internal fun openCounts(tile: DefenseTile): Triple<String, String, String> = Triple("${tile.counts.weak} weak", "${tile.neutral} neutral", "${tile.resists} resist")

/** An open type as a full row: symbol and name, then its counts in words (the weak count in the error ink); the error edge says it is open. */
@Composable
private fun OpenRow(tile: DefenseTile, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val words = "${tile.type}: ${defenseCounts(tile)}. Open"
    PixelSurface(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = words; role = Role.Button; onClick("Show the team") { onOpen(); true } },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, border = c.error, onClick = onOpen,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = CELL_PAD),
            horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeIcon(tile.type, size = 24.dp)
            FitText(tile.type, cardName(t), Modifier.weight(1f))
            val (weak, neutral, resist) = openCounts(tile)
            Text(weak, style = t.body.copy(fontWeight = FontWeight.Bold), color = c.error, maxLines = 1, softWrap = false)
            Text("· $neutral · $resist", style = t.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}

/** All 18 tiles, [typeGridColumns] to a row; each tile is at least 56dp tall on its own, never stretched to its neighbour. */
@Composable
private fun TypeGrid(tiles: List<DefenseTile>, onOpen: (DefenseTile) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val columns = typeGridColumns(maxWidth.value, CELL_GAP.value)
    Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        tiles.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                row.forEach { tile -> TypeTile(tile, Modifier.weight(1f)) { onOpen(tile) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The edge's colour: error for a shared weakness, the teal value colour for a shared resist, else the quiet outline. */
@Composable
private fun edgeColour(edge: TileEdge): Color = when (edge) {
    TileEdge.WEAK -> MaterialTheme.colorScheme.error
    TileEdge.RESISTED -> MaterialTheme.pokiColors.value
    TileEdge.PLAIN -> MaterialTheme.colorScheme.outlineVariant
}

private val TYPE_EDGE = 4.dp

/** A cream tile with a 4dp type-colour strip at its left: the symbol and name on top, the weak count big under them, in ink. */
@Composable
private fun TypeTile(tile: DefenseTile, modifier: Modifier, onOpen: () -> Unit) {
    val strip = LocalPokiTypeColors.current[tile.type].tint
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val edge = tileEdge(tile)
    val words = "${tile.type}: ${defenseCounts(tile)}" + when (edge) { TileEdge.WEAK -> ". Two or more weak"; TileEdge.RESISTED -> ". Two or more resist"; TileEdge.PLAIN -> "" }
    PixelSurface(
        modifier.clearAndSetSemantics { contentDescription = words; role = Role.Button; onClick("Show the team") { onOpen(); true } },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, border = edgeColour(edge), onClick = onOpen,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .drawBehind { drawRect(strip, size = Size(TYPE_EDGE.toPx(), size.height)) }
                .padding(start = TYPE_EDGE + 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TypeIcon(tile.type, size = 20.dp)
                FitText(tile.type, t.caption, Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${tile.counts.weak}", style = t.numberMid, color = if (edge == TileEdge.WEAK) c.error else c.onSurface, maxLines = 1, softWrap = false)
                Text("weak", Modifier.padding(bottom = 2.dp), style = t.caption, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
    }
}
