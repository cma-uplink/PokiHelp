package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.weakness.exposureTone
import app.pokihelp.feature.teams.weakness.timesText

private enum class Stand(val label: String, val icon: ImageVector, val tone: StatusTone) {
    WEAK("Weak", PixelIcons.warn, StatusTone.BAD), NEUTRAL("Neutral", PixelIcons.status, StatusTone.NEUTRAL), RESISTS("Resists", PixelIcons.shield, StatusTone.GOOD)
}

/** The 18 attacking types against the six, the open ones first. A tile opens the six; from there the weakness screen has fixes and who walls it. */
@Composable
internal fun DefenseTab(part: DefensePart, updating: Boolean, onOpenWeakness: (type: String) -> Unit, onFix: ((Problem) -> Unit)? = null) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    if (part.filled == 0) {
        Muted("Add Pokémon to see which types your team is open to.")
        return
    }
    UpdatingText(updating)
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "Each tile counts your Pokémon that are weak, neutral or resist" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg), verticalAlignment = Alignment.CenterVertically,
    ) {
        Stand.entries.forEach { s ->
            Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(s.icon, null)
                Text(s.label, style = MaterialTheme.pokiType.body)
            }
        }
    }
    if (part.noAbility.isNotEmpty()) NoteRow("${nameList(part.noAbility)}: no ability chosen yet, so only types are counted.")
    val open = part.open
    val grid: @Composable (List<DefenseTile>) -> Unit = { tiles ->
        TileGrid(tiles, { it.type }, { "${it.type}: ${defenseCounts(it)}" + if (it.open) ". Open" else "" }, { opened = it.type }) { CountCells(it) }
    }
    if (open.isEmpty()) TileSection("No shared weak spot", PixelIcons.check) { grid(part.types) }
    else {
        TileSection("Open to", PixelIcons.warn) {
            grid(open)
            if (onFix != null) FixButton(Problem.OpenType(open.first().type), onFix)
        }
        TileSection("Other types", PixelIcons.shield) { grid(part.types - open.toSet()) }
    }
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
                MemberRow(h.form, h.note, "${timesText(h.multiplier)} $word", icon, exposureTone(h.multiplier), listOfNotNull(h.form.name, "${timesText(h.multiplier).drop(1)} times damage", word, h.note).joinToString(", "))
            }
            if (tile.open && onFix != null) FixButton(Problem.OpenType(tile.type)) { opened = null; onFix(it) }
            PixelButton("More on ${tile.type}", { opened = null; onOpenWeakness(tile.type) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.search)
        }
    }
}

/** Weak, neutral, resists as three even cells; a zero stays quiet so the numbers that matter stand out. */
@Composable
private fun CountCells(tile: DefenseTile) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    listOf(tile.counts.weak, tile.neutral, tile.resists).forEachIndexed { i, n ->
        val side = Stand.entries[i]
        val (bg, fg) = when {
            n == 0 -> null to c.onSurfaceVariant
            side == Stand.WEAK -> c.errorContainer to c.onErrorContainer
            side == Stand.NEUTRAL -> c.surfaceContainerHigh to c.onSurface
            else -> x.successContainer to x.onSuccessContainer
        }
        Row(
            Modifier.weight(1f).then(if (bg != null) Modifier.background(bg, PixelShapes.c2) else Modifier).padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (n > 0) PixelIcon(side.icon, null, size = 12.dp)
            Text("$n", style = MaterialTheme.pokiType.table14, color = fg, maxLines = 1, softWrap = false)
        }
    }
}
