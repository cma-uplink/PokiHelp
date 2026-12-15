package app.pokihelp.feature.calc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.feature.teams.ItemTile

/** Side by side needs this much width per unit of font scale; below it (320dp at 1.3) A sits above B. */
private val SIDE_BY_SIDE = 240.dp

/** The pinned attacker A and the live attacker B against the same defender: two columns, a plain verdict, then what differs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompareCard(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier) {
    val v = state.compareView ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionCard(title = null, modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f).clearAndSetSemantics { heading(); contentDescription = "Compare, against ${v.defender.name}" },
                horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Compare", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text("· vs", style = MaterialTheme.pokiType.body, color = muted)
                    SpriteSlot(v.defender.spriteId, v.defender.types.first(), 32.dp, contentDescription = null)
                    Text(breakAfterHyphen(v.defender.name), style = MaterialTheme.pokiType.body)
                }
            }
            HelpButton(COMPARE_HELP)
            PixelIconButton(PixelIcons.swap, "Swap A and B", actions::onSwapCompare)
            PixelIconButton(PixelIcons.cross, "Close compare", actions::onCloseCompare)
        }
        Text("A is saved. Change the calc below to see B.", style = MaterialTheme.pokiType.body, color = muted)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= SIDE_BY_SIDE * LocalDensity.current.fontScale) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    CompareSide(v.a, v.defender.name, Modifier.weight(1f))
                    CompareSide(v.b, v.defender.name, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    CompareSide(v.a, v.defender.name)
                    DashedDivider()
                    CompareSide(v.b, v.defender.name)
                }
            }
        }
        VerdictBanner(v.verdict)
        v.speed?.let { IconLine(PixelIcons.bolt, it) }
        DiffTable(v.rows)
    }
}

/** "A" or "B" on a tile: A in the calm colour (saved), B in the gold of the live calc. */
@Composable
private fun SideBadge(label: String) {
    val c = MaterialTheme.colorScheme
    PixelSurface(shape = PixelShapes.c2, color = if (label == "A") c.tertiaryContainer else c.primaryContainer) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.pokiType.cardTitle)
    }
}

private fun sideWord(label: String) = if (label == "A") "pinned" else "now"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompareSide(side: CompareColumn, defender: String, modifier: Modifier = Modifier) {
    val summary = compareSummary(side, defender)
    // TalkBack hears the column as one sentence.
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SideBadge(side.label)
            Text(sideWord(side.label), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SpriteSlot(side.species.spriteId, side.species.types.first(), 56.dp, contentDescription = null)
        Text(breakAfterHyphen(side.species.name), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(side.move.name, style = MaterialTheme.pokiType.body)
            TypeChip(side.move.type, size = ChipSize.Sm)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            side.itemId?.let { ItemTile(it, side.species.types.takeIf { side.species.isMega }, size = 24.dp) }
            Text(side.itemName, style = MaterialTheme.pokiType.body)
        }
        MiniHpBar(side.damage)
        Text(side.range, style = MaterialTheme.pokiType.table14, fontWeight = FontWeight.Medium)
        KoVerdictBadge(side.badge, side.kind, compact = true)
    }
}

/** The result card's HP bar in small: green is left for sure, hatched yellow is the roll range, the rest is gone. */
@Composable
private fun MiniHpBar(r: MoveDamage) {
    val seg = hpSegments(r)
    val types = LocalPokiTypeColors.current
    val safe = types["grass"].accent
    val hatch = types["electric"].chip
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val x0 = if (seg.safe > 0) maxOf(size.width * seg.safe.toFloat(), 2.dp.toPx()) else 0f
        val x1 = maxOf(size.width * seg.rollEnd.toFloat(), x0)
        drawRect(track)
        drawRect(safe, size = Size(x0, size.height))
        clipRect(left = x0, right = x1) {
            drawRect(hatch, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height))
            var x = x0 - size.height
            while (x < x1) {
                drawLine(Color.Black.copy(alpha = 0.25f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2.dp.toPx())
                x += 6.dp.toPx()
            }
        }
    }
}

@Composable
private fun VerdictBanner(verdict: CompareVerdict) {
    val c = MaterialTheme.colorScheme
    PixelSurface(Modifier.fillMaxWidth(), shape = PixelShapes.c4, color = c.surfaceContainerHighest, contentColor = c.onSurface) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = Spacing.sm).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelIcon(if (verdict.winner == CompareWinner.SAME) PixelIcons.info else PixelIcons.trophy, null)
            Text(verdict.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun IconLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) =
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(icon, null)
        Text(text, style = MaterialTheme.pokiType.body)
    }

private const val LABEL_WEIGHT = 0.8f

/** Only what differs, A beside B under the same badges as the columns. Past [COMPARE_ROWS_SHOWN] rows the rest waits behind a row. */
@Composable
private fun DiffTable(rows: List<DiffRow>) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (rows.isEmpty()) {
        Text("A and B are the same so far.", style = MaterialTheme.pokiType.body, color = muted)
        return
    }
    var all by rememberSaveable { mutableStateOf(false) }
    val folds = rows.size > COMPARE_ROWS_SHOWN
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { heading(); contentDescription = "What's different" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("What's different", Modifier.weight(LABEL_WEIGHT), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
            Row(Modifier.weight(1f)) { SideBadge("A") }
            Row(Modifier.weight(1f)) { SideBadge("B") }
        }
        (if (all || !folds) rows else rows.take(COMPARE_ROWS_SHOWN)).forEach { r ->
            DashedDivider()
            Row(
                Modifier.fillMaxWidth().padding(vertical = Spacing.xs).clearAndSetSemantics { contentDescription = diffSpoken(r) },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(r.label, Modifier.weight(LABEL_WEIGHT), style = MaterialTheme.pokiType.body, color = muted)
                DiffCellView(r.a, Modifier.weight(1f))
                DiffCellView(r.b, Modifier.weight(1f))
            }
        }
        if (folds) ExpandRow(if (all) "Show fewer" else "Show all differences", all, { all = !all }, "the differences", trailing = if (all) null else "${rows.size - COMPARE_ROWS_SHOWN} more")
    }
}

/** Art above the words, so a narrow cell never squeezes a name beside a sprite. */
@Composable
private fun DiffCellView(cell: DiffCell, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        cell.species?.let { SpriteSlot(it.spriteId, it.types.first(), 40.dp, contentDescription = null) }
        cell.itemId?.let { ItemTile(it, cell.megaTypes, size = 24.dp) }
        cell.status?.takeIf { it != Status.NONE }?.let { StatusIcon(it) }
        Text(breakAfterHyphen(cell.text), style = MaterialTheme.pokiType.body)
        cell.moveType?.let { TypeChip(it, size = ChipSize.Sm) }
        cell.nature?.let { NatureArrows(it) }
    }
}

/** The nature picker's arrows, short: up in the success colour, down in the error colour. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NatureArrows(n: Nature) {
    val plus = n.plus
    val minus = n.minus
    if (plus == null || minus == null) {
        Text("No change", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        listOf(Triple(PixelIcons.arrowUp, plus, MaterialTheme.pokiColors.success), Triple(PixelIcons.arrowDown, minus, MaterialTheme.colorScheme.error)).forEach { (icon, stat, colour) ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(icon, null, tint = colour)
                Text(stat.short, style = MaterialTheme.pokiType.body, color = colour)
            }
        }
    }
}

private val previewCompareState: CalcUiState get() {
    val i = defaultInputs(previewCalcData)
    return buildState(i.copy(compare = i.attacker, attacker = i.attacker.copy(item = "choiceband", nature = Nature.JOLLY)), previewCalcData)
}

@Preview(showBackground = true, widthDp = 411) @Composable private fun CompareLight() =
    PokiHelpTheme(darkTheme = false) { androidx.compose.material3.Surface { CompareCard(previewCompareState, object : CalcActions {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF1B1B1F) @Composable private fun CompareNarrowDark() =
    PokiHelpTheme(darkTheme = true) { androidx.compose.material3.Surface { CompareCard(previewCompareState, object : CalcActions {}) } }
