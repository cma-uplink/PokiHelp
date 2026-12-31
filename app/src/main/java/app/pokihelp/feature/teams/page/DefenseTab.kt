package app.pokihelp.feature.teams.page

import app.pokihelp.feature.guide.LESSON_IMPROVE
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.weakness.timesText

/** A Defense tile's edge (B20): open for a type the team is open to, as the line above the grid counts it; solid when two or more resist and fewer than two are weak; else plain. */
internal fun tileEdge(tile: DefenseTile): TileEdge = when {
    tile.open -> TileEdge.OPEN
    tile.resists >= 2 && tile.counts.weak < 2 -> TileEdge.SOLID
    else -> TileEdge.PLAIN
}

/** What the grid's numbers and edges mean, behind the tab's "?" (wave 3 item 6). */
internal val DEFENSE_HELP = HelpTopic(
    "Defense",
    listOf(
        "Each tile is an attacking type. The number is how many of your team are weak to it.",
        "Red edge: your team is open to it, as at the top. Two or more are weak and fewer resist.",
        "Teal edge: two or more resist it and fewer than two are weak.",
        "Abilities and held items count. Tap a type to see who is weak, neutral or resists it, and to find fixes.",
    ),
    lesson = LESSON_IMPROVE,
)

/** The grid's tiles in type order, so a type is always in the same place. */
internal fun gridTiles(part: DefensePart): List<DefenseTile> = ALL_TYPES.mapNotNull { t -> part.types.firstOrNull { it.type == t } }

/** A Defense tile as the shared grid shows it: how many are weak, its edge, and the counts in words for TalkBack. */
internal fun defenseCell(tile: DefenseTile): GridCell {
    val edge = tileEdge(tile)
    val spoken = "${tile.type}: ${defenseCounts(tile)}" + when (edge) { TileEdge.OPEN -> ". Your team is open to it"; TileEdge.SOLID -> ". Two or more resist"; TileEdge.PLAIN -> "" }
    return GridCell(tile.type, tile.counts.weak, "weak", edge, spoken)
}

/** One opened tile's members in three groups, weak first; an empty group is left out. An immune member counts as resisting. */
internal fun exposureGroups(tile: DefenseTile): List<Pair<String, List<Exposure>>> = listOf(
    "Weak" to tile.hits.filter { it.multiplier > 1.0 },
    "Neutral" to tile.hits.filter { it.multiplier == 1.0 },
    "Resists" to tile.hits.filter { it.multiplier < 1.0 },
).filter { it.second.isNotEmpty() }

/** What the word beside the pictures leaves out: a double weakness or resist, an immunity, and the ability or item behind it. */
internal fun exposureNote(h: Exposure): String? {
    val times = timesText(h.multiplier).takeUnless { h.multiplier == 2.0 || h.multiplier == 1.0 || h.multiplier == 0.5 }
    if (times == null && h.note == null) return null
    return "${displayName(h.form)}: ${listOfNotNull(if (h.multiplier == 0.0) "immune" else times, h.note).joinToString(", ")}"
}

/**
 * Defense (T4): "Open to" and its types, then the 18 attacking types as tiles with how many of the six are weak: a red edge with a
 * triangle for a shared weakness, a teal one with a check for a shared resist. A tile opens who is weak, neutral or resists (T4a);
 * a picture there opens that Pokémon's slot ([onEdit]), "Fix this weakness" the builder with the type filled in ([onFix], null while it is not
 * there), and the row under it the weakness page: who carries the type and who walls it.
 */
@Composable
internal fun DefenseTab(part: DefensePart, updating: Boolean, onEdit: (Int) -> Unit = {}, onFix: ((type: String) -> Unit)? = null, onOpenWeakness: (type: String) -> Unit) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    if (part.filled == 0) {
        Muted("Add Pokémon to see which types your team is open to.", Modifier.padding(top = Spacing.lg))
        return
    }
    UpdatingText(updating)
    val open = part.open
    TypeHeadRow(
        if (open.isEmpty()) "No shared weak spot" else "Open to", open.map { it.type }, defenseWord(open.size),
        if (open.isEmpty()) StatusTone.GOOD else if (open.size >= 3) StatusTone.BAD else StatusTone.WARN, DEFENSE_HELP,
    )
    Box(Modifier.tourSpot(TourSpot.TeamDefense)) { TypeCountGrid(gridTiles(part).map(::defenseCell)) { type -> opened = type } }
    if (part.noAbility.isNotEmpty()) Muted("${nameList(part.noAbility)}: no ability chosen yet, so only types are counted.", Modifier.padding(top = Spacing.sm))
    part.types.firstOrNull { it.type == opened }?.let { tile -> ExposureSheet(tile, { opened = null }, { opened = null; onEdit(it) }, onFix?.let { f -> { opened = null; f(tile.type) } }) { opened = null; onOpenWeakness(tile.type) } }
}

/** T4a: the type, then a row each for who is weak, neutral and resists. */
@Composable
internal fun ExposureSheet(tile: DefenseTile, onDismiss: () -> Unit, onEdit: (Int) -> Unit, onFix: (() -> Unit)?, onOpenWeakness: () -> Unit) = TypeSheet(tile.type, onDismiss) {
    exposureGroups(tile).forEachIndexed { i, (word, hits) ->
        if (i > 0) PixelDivider()
        val tone = when (word) { "Weak" -> StatusTone.BAD; "Resists" -> StatusTone.GOOD; else -> StatusTone.NEUTRAL }
        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.width(80.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    statusGlyph(tone)?.let { PixelGlyph(it, height = 9.dp, tint = statusInk(tone)) }
                    Text(word, style = MaterialTheme.pokiType.label, color = if (tone == StatusTone.NEUTRAL) MaterialTheme.colorScheme.onSurfaceVariant else statusInk(tone))
                }
                // The 48dp targets touch, so the 40dp sprites stand 8dp apart; the first target reaches 4dp out to the left.
                FlowRow(Modifier.weight(1f).offset(x = -Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    hits.forEach { h ->
                        Box(
                            Modifier.drawnHeight(Sprites.row).size(48.dp).semantics { contentDescription = listOfNotNull(displayName(h.form), exposureWord(h.multiplier), h.note).joinToString(", ") }
                                .pixelClickable(role = Role.Button, onClickLabel = "Open its set") { onEdit(h.slot) },
                            contentAlignment = Alignment.Center,
                        ) { SpriteSlot(h.form.spriteId, h.form.types.first(), Sprites.row, shiny = LocalSlotShiny.current(h.slot), ownSet = LocalSlotSet.current(h.slot), contentDescription = null) }
                    }
                }
                Text("${hits.size}", style = MaterialTheme.pokiType.numberMid)
            }
            hits.mapNotNull(::exposureNote).forEach { Text(it, Modifier.padding(top = Spacing.xs), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (onFix != null) PixelButton(FIX_WEAKNESS, onFix, Modifier.fillMaxWidth().padding(top = Spacing.md), spokenText = "$FIX_WEAKNESS: ${tile.type}")
    EngineLinkRow("Who attacks with ${tile.type}", null, onOpenWeakness)
}
