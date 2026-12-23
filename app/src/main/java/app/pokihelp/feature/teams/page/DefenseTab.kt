package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PokiTypography
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.art.typeIconSide
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.domain.ALL_TYPES
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.weakness.exposureTone
import app.pokihelp.feature.teams.weakness.timesText

private enum class Stand(val label: String, val icon: ImageVector, val tone: StatusTone) {
    WEAK("Weak", PixelIcons.warn, StatusTone.BAD), NEUTRAL("Neutral", PixelIcons.status, StatusTone.NEUTRAL), RESISTS("Resists", PixelIcons.shield, StatusTone.GOOD)
}

/** The 18 attacking types against the six, the open ones first. A cell opens the six; from there the weakness screen has fixes and who walls it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DefenseTab(part: DefensePart, updating: Boolean, onOpenWeakness: (type: String) -> Unit) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    if (part.filled == 0) {
        Muted("Add Pokémon to see which types your team is open to.")
        return
    }
    UpdatingText(updating)
    val open = part.open
    val heading: @Composable (String) -> Unit = { title ->
        FlowRow(
            Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) { contentDescription = "$title. Each cell counts your Pokémon that are weak, neutral or resist" },
            horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
            Legend()
        }
    }
    val grid: @Composable (List<DefenseTile>) -> Unit = { tiles -> DefenseGrid(tiles) { opened = it.type } }
    if (open.isEmpty()) { heading("No shared weak spot"); grid(part.types) }
    else {
        heading("Open to"); grid(open)
        Text("Other types", Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
        grid(part.types - open.toSet())
    }
    if (part.noAbility.isNotEmpty()) NoteRow("${nameList(part.noAbility)}: no ability chosen yet, so only types are counted.")
    Muted("Open: two or more are weak and fewer resist. Abilities and held items count.")

    part.types.firstOrNull { it.type == opened }?.let { tile ->
        TypeSheet(tile.type, "${tile.type} attacks", { opened = null }) {
            Text("${defenseCounts(tile)}. ${coveredBy(tile)}", style = MaterialTheme.pokiType.body)
            tile.hits.forEach { h ->
                val (word, icon) = when {
                    h.multiplier > 1.0 -> "Weak" to PixelIcons.warn
                    h.multiplier == 1.0 -> "Neutral" to PixelIcons.status
                    h.multiplier > 0.0 -> "Resists" to PixelIcons.shield
                    else -> "Immune" to PixelIcons.immune
                }
                MemberRow(h.form, h.note, "${timesText(h.multiplier)} $word", icon, exposureTone(h.multiplier), listOfNotNull(displayName(h.form), "${timesText(h.multiplier).drop(1)} times damage", word, h.note).joinToString(", "), LocalSlotShiny.current(h.slot))
            }
            PixelButton("Find fixes", { opened = null; onOpenWeakness(tile.type) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.search, shorter = listOf("Fixes"), spokenText = "Fixes for ${tile.type}")
        }
    }
}

/** The three counts' glyphs in words, at the end of the heading row. */
@Composable
private fun Legend() = Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
    Stand.entries.forEach { s ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(s.icon, null, size = Dense.glyph)
            Text(s.label, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val CELL_GAP = 6.dp
private val CELL_PAD = 8.dp
private val COUNT_GLYPH = 12.dp

/** Cells in even columns, [defenseColumns] to a row; each cell is at least 48 dp tall on its own, never stretched to its neighbour. */
@Composable
private fun DefenseGrid(tiles: List<DefenseTile>, onOpen: (DefenseTile) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val symbol = typeIconSide(24.dp)
    val need = remember(measurer, density, t, symbol) {
        val name = ALL_TYPES.maxOf { measurer.measure(it.replaceFirstChar(Char::uppercase), cardName(t)).size.width }
        val digits = measurer.measure("88", t.numberDense).size.width
        with(density) { (CELL_PAD * 2 + symbol + CELL_GAP * 3 + name.toDp() + (COUNT_GLYPH + 3.dp + digits.toDp()) * 3).value }
    }
    val columns = defenseColumns(maxWidth.value, need, CELL_GAP.value)
    Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        tiles.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                row.forEach { tile -> DefenseCell(tile, Modifier.weight(1f)) { onOpen(tile) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun cardName(t: PokiTypography) = t.body.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.01).em)

/** A type's cell: its symbol and name, then weak, neutral and resists counts. Open ones get an error edge. */
@Composable
private fun DefenseCell(tile: DefenseTile, modifier: Modifier, onOpen: () -> Unit) {
    val colors = LocalPokiTypeColors.current[tile.type]
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val t = MaterialTheme.pokiType
    val words = "${tile.type}: ${defenseCounts(tile)}" + if (tile.open) ". Open" else ""
    PixelSurface(
        modifier.clearAndSetSemantics { contentDescription = words; role = Role.Button; onClick("Show the team") { onOpen(); true } },
        shape = PixelShapes.c4, color = colors.tint, contentColor = colors.onTint, border = if (tile.open) c.error else c.outlineVariant, onClick = onOpen,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = CELL_PAD),
            horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically,
        ) {
            TypeIcon(tile.type, size = 24.dp)
            Text(tile.type, Modifier.weight(1f), style = cardName(t), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Count(Stand.WEAK.icon, tile.counts.weak, c.error)
            Count(Stand.NEUTRAL.icon, tile.neutral, null)
            Count(Stand.RESISTS.icon, tile.resists, x.success)
        }
    }
}

/** A glyph and a count: weak and resists light up in [lit] (700) when above zero; a zero and the neutral count stay quiet (400). */
@Composable
private fun Count(icon: ImageVector, n: Int, lit: Color?) = Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
    val on = lit != null && n > 0
    PixelIcon(icon, null, size = COUNT_GLYPH)
    Text(
        "$n", style = MaterialTheme.pokiType.numberDense.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
        color = if (on) lit!! else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
    )
}
