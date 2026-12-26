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
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.weakness.exposureTone
import app.pokihelp.feature.teams.weakness.timesText

/** A Defense tile's edge (B20): open when two or more are weak, solid when two or more resist (and fewer than two are weak), else plain. */
internal fun tileEdge(tile: DefenseTile): TileEdge = when {
    tile.counts.weak >= 2 -> TileEdge.OPEN
    tile.resists >= 2 -> TileEdge.SOLID
    else -> TileEdge.PLAIN
}

/** What the grid's numbers and edges mean, behind the tab's "?" (wave 3 item 6). */
internal val DEFENSE_HELP = HelpTopic(
    "Defense",
    listOf(
        "Each tile is an attacking type. The number is how many of your team are weak to it.",
        "Red edge: two or more are weak. Teal edge: two or more resist it.",
        "Open to (at the top): two or more are weak and fewer resist.",
        "Abilities and held items count. Tap a type to see who is weak, neutral or resists, and to find fixes.",
    ),
)

/** The grid's tiles in type order, so a type is always in the same place. */
internal fun gridTiles(part: DefensePart): List<DefenseTile> = ALL_TYPES.mapNotNull { t -> part.types.firstOrNull { it.type == t } }

/** A Defense tile as the shared grid shows it: how many are weak, its edge, and the counts in words for TalkBack. */
internal fun defenseCell(tile: DefenseTile): GridCell {
    val edge = tileEdge(tile)
    val spoken = "${tile.type}: ${defenseCounts(tile)}" + when (edge) { TileEdge.OPEN -> ". Two or more weak"; TileEdge.SOLID -> ". Two or more resist"; TileEdge.PLAIN -> "" }
    return GridCell(tile.type, tile.counts.weak, "weak", edge, spoken)
}

/** One opened tile's members in three groups, weak first, each with its members; an empty group is left out. */
internal fun exposureGroups(tile: DefenseTile): List<Pair<String, List<Exposure>>> = listOf(
    "Weak" to tile.hits.filter { it.multiplier > 1.0 },
    "Neutral" to tile.hits.filter { it.multiplier == 1.0 },
    "Resist" to tile.hits.filter { it.multiplier < 1.0 },
).filter { it.second.isNotEmpty() }

/**
 * The open types first, each a full row (B20 keeps them above), then all 18 types as the grid Offense shares ([TypeCountGrid]): the
 * type symbol, its name and how many are weak, the edge saying a shared weakness (red) or a shared resist (teal); the "?" says so in
 * words. A row or a tile opens a sheet with who is weak, neutral or resists; from there the weakness screen has fixes and who walls it.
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
    // Up to SUMMARY_ROWS_MAX open types get a row; past that the grid's red tiles say which, as on Offense.
    if (open.isNotEmpty() && open.size <= SUMMARY_ROWS_MAX) Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        open.forEach { tile ->
            val (weak, neutral, resist) = openCounts(tile)
            ProblemTypeRow(tile.type, weak, "· $neutral · $resist", "${tile.type}: ${defenseCounts(tile)}. Open") { opened = tile.type }
        }
    }
    GridHeader("All types", DEFENSE_HELP)
    TypeCountGrid(gridTiles(part).map(::defenseCell)) { type -> opened = type }
    if (part.noAbility.isNotEmpty()) NoteRow("${nameList(part.noAbility)}: no ability chosen yet, so only types are counted.", tone = StatusTone.WARN)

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

/** An open row's counts in words: "2 weak", "3 neutral", "1 resist". */
internal fun openCounts(tile: DefenseTile): Triple<String, String, String> = Triple("${tile.counts.weak} weak", "${tile.neutral} neutral", "${tile.resists} resist")
