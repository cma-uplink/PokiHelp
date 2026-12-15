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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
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
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.feature.teams.ItemTile

/** Side by side needs this much width per unit of font scale; below it (320dp at 1.3) A sits above B. */
private val SIDE_BY_SIDE = 240.dp

/** The same for the table's three columns; below it a row's label sits above its two cells, so long words keep their size. */
private val THREE_COLUMNS = 330.dp


/** The pinned attacker A and the live attacker B against the same defender: two columns, a plain verdict, then what differs. */
@Composable
internal fun CompareCard(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier) {
    if (state.inputs.compare == null) return
    // A newer edit cancels the running calc; the card keeps the last answer meanwhile, so it never blinks.
    val view by produceState<CompareView?>(null, state.inputs) { actions.compare(state.inputs)?.let { value = it } }
    view?.let { CompareCardContent(it, actions, modifier) } ?: SkeletonBlock(modifier.fillMaxWidth().height(240.dp))
}

@Composable
private fun CompareCardContent(v: CompareView, actions: CalcActions, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionCard(title = null, modifier) {
        CompareHeader(v.defender, actions)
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

/**
 * "Compare · vs [sprite] Incineroar" beside the three buttons when all of it fits on that line; else "vs [sprite] name" gets the
 * full width below, where every name in the data keeps its words whole (CompareHeaderFitTest).
 */
@Composable
private fun CompareHeader(defender: Species, actions: CalcActions) {
    val title = MaterialTheme.typography.titleMedium
    val body = MaterialTheme.pokiType.body
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun px(text: String, style: TextStyle) = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
    val versus: @Composable (String, Modifier) -> Unit = { word, m ->
        Row(m, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(word, style = body, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
            SpriteSlot(defender.spriteId, defender.types.first(), HEADER_SPRITE_DP.dp, contentDescription = null)
            WholeWords(defender.name, body, Modifier.weight(1f, fill = false))
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val beside = headerFitsBeside((px("Compare", title) + px("· vs", body) + px(defender.name, body)) / density.density, maxWidth.value)
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clearAndSetSemantics { heading(); contentDescription = "Compare, against ${defender.name}" },
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Compare", style = title, softWrap = false)
                    if (beside) versus("· vs", Modifier.weight(1f, fill = false))
                }
                HelpButton(COMPARE_HELP)
                PixelIconButton(PixelIcons.swap, "Swap A and B", actions::onSwapCompare)
                PixelIconButton(PixelIcons.cross, "Close compare", actions::onCloseCompare)
            }
            if (!beside) versus("vs", Modifier.fillMaxWidth().clearAndSetSemantics {}) // the heading already says the name
        }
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
        WholeWords(side.species.name, MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            WholeWords(side.move.name, MaterialTheme.pokiType.body)
            TypeChip(side.move.type, size = ChipSize.Sm)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            side.itemId?.let { ItemTile(it, side.species.types.takeIf { side.species.isMega }, size = 24.dp) }
            WholeWords(side.itemName, MaterialTheme.pokiType.body, Modifier.weight(1f))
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
        // A polite live region: TalkBack says the new verdict after an edit, once it has finished what it was saying.
        val spoken = (listOf(verdict.text + ".") + verdict.notes).joinToString(" ") { spokenKo(it) }
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = Spacing.sm).clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelIcon(if (verdict.winner == CompareWinner.SAME) PixelIcons.info else PixelIcons.trophy, null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(verdict.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                verdict.notes.forEach { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
            }
        }
    }
}

/** [text] wrapped only at spaces and after hyphens, with no word ever split: when its longest word is wider than the space, the text shrinks until that word fits. */
@Composable
private fun WholeWords(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val widest = remember(text, style, measurer) { nameWords(text).maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } }
        val scale = wordScale(widest, constraints.maxWidth)
        Text(breakAfterHyphen(text), style = if (scale == 1f) style else style.copy(fontSize = style.fontSize * scale))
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
    val title: @Composable (Modifier) -> Unit = { Text("What's different", it, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= THREE_COLUMNS * LocalDensity.current.fontScale
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Column(Modifier.clearAndSetSemantics { heading(); contentDescription = "What's different" }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (!wide) title(Modifier)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (wide) title(Modifier.weight(LABEL_WEIGHT))
                    Row(Modifier.weight(1f)) { SideBadge("A") }
                    Row(Modifier.weight(1f)) { SideBadge("B") }
                }
            }
            (if (all || !folds) rows else rows.take(COMPARE_ROWS_SHOWN)).forEach { r ->
                DashedDivider()
                Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs).clearAndSetSemantics { contentDescription = diffSpoken(r) }) {
                    if (!wide) Text(r.label, style = MaterialTheme.pokiType.body, color = muted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        if (wide) Text(r.label, Modifier.weight(LABEL_WEIGHT), style = MaterialTheme.pokiType.body, color = muted)
                        DiffCellView(r.a, Modifier.weight(1f))
                        DiffCellView(r.b, Modifier.weight(1f))
                    }
                }
            }
            if (folds) ExpandRow(if (all) "Show fewer" else "Show all differences", all, { all = !all }, "the differences", trailing = if (all) null else "${rows.size - COMPARE_ROWS_SHOWN} more")
        }
    }
}

/** Art above the words, so a narrow cell never squeezes a name beside a sprite. */
@Composable
private fun DiffCellView(cell: DiffCell, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        cell.species?.let { SpriteSlot(it.spriteId, it.types.first(), 40.dp, contentDescription = null) }
        cell.itemId?.let { ItemTile(it, cell.megaTypes, size = 24.dp) }
        cell.status?.takeIf { it != Status.NONE }?.let { StatusIcon(it) }
        WholeWords(cell.text, MaterialTheme.pokiType.body)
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

private val previewCompare: CompareView get() {
    val i = toggleCompare(defaultInputs(previewCalcData))
    return compareView(previewCalcData, i.copy(attacker = i.attacker.copy(item = "choiceband", nature = Nature.JOLLY)))!!
}

@Preview(showBackground = true, widthDp = 411) @Composable private fun CompareLight() =
    PokiHelpTheme(darkTheme = false) { Surface { CompareCardContent(previewCompare, object : CalcActions {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF1B1B1F) @Composable private fun CompareNarrowDark() =
    PokiHelpTheme(darkTheme = true) { Surface { CompareCardContent(previewCompare, object : CalcActions {}) } }
