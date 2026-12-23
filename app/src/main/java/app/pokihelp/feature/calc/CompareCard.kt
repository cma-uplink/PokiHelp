package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.HpBarColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.HelpSheet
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
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.share.ShareIcons

/**
 * The pinned attacker A and the live attacker B against the same defender, the answer first: verdict, then A and B side by side
 * at every width, then only what differs. Vertical gaps are [Rhythm]'s.
 */
@Composable
internal fun CompareCard(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier) {
    if (state.inputs.compare == null) return
    // A newer edit cancels the running calc; the card keeps the last answer meanwhile, so it never blinks or changes height.
    val view by produceState(actions.lastCompare(state.inputs), state.inputs) { actions.compare(state.inputs)?.let { value = it } }
    view?.let { CompareCardContent(it, actions, modifier) } ?: SkeletonBlock(modifier.fillMaxWidth().height(360.dp))
}

@Composable
private fun CompareCardContent(v: CompareView, actions: CalcActions, modifier: Modifier = Modifier) {
    val scale = LocalDensity.current.fontScale
    SectionCard(title = null, modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxWidth
            val layout = compareLayout(width.value, scale)
            Column {
                CompareHeader(v.defender, actions, layout.full, width)
                Spacer(Modifier.height(Rhythm.header))
                VerdictBanner(v.verdict)
                Spacer(Modifier.height(Rhythm.block))
                CompareSides(v, layout.full, (width - Rhythm.block) / 2)
                v.speed?.let { Spacer(Modifier.height(Rhythm.block)); IconLine(PixelIcons.bolt, it) }
                if (v.rows.isEmpty()) {
                    Spacer(Modifier.height(Rhythm.block))
                    Text("A is saved. Change the calc below to see B.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Spacer(Modifier.height(Rhythm.section))
                    DiffTable(v.rows, layout.threeColumns)
                }
            }
        }
    }
}

/**
 * Title row: "Compare" and its actions. With room, the target sits beside the title and help, swap and close are buttons; else
 * the target has its own line, where every name in the data keeps its words whole (CompareHeaderFitTest), and help and swap
 * share one menu.
 */
@Composable
private fun CompareHeader(defender: Species, actions: CalcActions, full: Boolean, width: Dp) {
    HelpInTopBar(COMPARE_HELP, order = 1) // merged into the screen's one "?" in the top bar
    val title = MaterialTheme.typography.titleMedium
    val body = MaterialTheme.pokiType.body
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun px(text: String, style: TextStyle) = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
    val versus: @Composable (String, Modifier) -> Unit = { word, m ->
        Row(m, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(word, style = body, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
            SpriteSlot(defender.spriteId, defender.types.first(), HEADER_SPRITE_DP.dp, contentDescription = null)
            WholeWords(displayName(defender), body, Modifier.weight(1f, fill = false))
        }
    }
    val beside = full && headerFitsBeside((px("Compare", title) + px("· vs", body) + px(displayName(defender), body)) / density.density, width.value)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clearAndSetSemantics { heading(); contentDescription = "Compare, against ${displayName(defender)}" },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Compare", style = title, softWrap = false)
            if (beside) versus("· vs", Modifier.weight(1f, fill = false))
        }
        if (full) {
            PixelIconButton(PixelIcons.swap, "Swap A and B", actions::onSwapCompare)
        } else CompareMenu(actions)
        PixelIconButton(PixelIcons.cross, "Close compare", actions::onCloseCompare)
    }
    if (!beside) versus("vs", Modifier.fillMaxWidth().clearAndSetSemantics {}) // the heading already says the name
}

@Composable
private fun CompareMenu(actions: CalcActions) {
    var menu by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    PixelIconButton(ShareIcons.more, "Compare options", { menu = true })
    if (menu) ActionSheet(
        "Compare",
        listOf(
            SheetAction("Swap A and B", PixelIcons.swap, "The saved attacker becomes the live one.") { actions.onSwapCompare() },
            SheetAction("How Compare works", PixelIcons.info) { help = true },
        ),
    ) { menu = false }
    if (help) HelpSheet(COMPARE_HELP) { help = false }
}

/** "A" or "B" on a tile: A in the calm colour (saved), B in the secondary colour (live); gold is only selection. */
@Composable
private fun SideBadge(label: String) {
    val c = MaterialTheme.colorScheme
    PixelSurface(shape = PixelShapes.c2, color = if (label == "A") c.tertiaryContainer else c.secondaryContainer) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.pokiType.cardTitle)
    }
}

private fun sideWord(label: String) = if (label == "A") "pinned" else "now"

/**
 * Two equal columns. Each text row takes the taller side's line count, so bars, ranges and badges line up across. [full] adds
 * the move and item; without room they wait in "What's different", and the result card below always shows B's.
 */
@Composable
private fun CompareSides(v: CompareView, full: Boolean, width: Dp) {
    val measurer = rememberTextMeasurer()
    val px = with(LocalDensity.current) { width.roundToPx() }
    val itemPx = with(LocalDensity.current) { (width - ITEM_TILE - ITEM_GAP).roundToPx() }
    @Composable fun lines(style: TextStyle, available: Int, text: (CompareColumn) -> String): Int =
        listOf(v.a, v.b).maxOf { measurer.measure(breakAfterHyphen(text(it)), style, constraints = Constraints(maxWidth = available)).lineCount }
    val name = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
    val body = MaterialTheme.pokiType.body
    val nameLines = lines(name, px) { displayName(it.species) }
    val moveLines = lines(body, px) { it.move.name }
    val itemLines = lines(body, itemPx) { it.itemName }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        for (side in listOf(v.a, v.b)) {
            val summary = compareSummary(side, v.defender.name)
            // TalkBack hears the column as one sentence.
            Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = summary }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(side.species.spriteId, side.species.types.first(), Sprites.hero, contentDescription = null)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SideBadge(side.label)
                        Text(sideWord(side.label), style = body, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
                    }
                }
                WholeWords(displayName(side.species), name, minLines = nameLines)
                if (full) {
                    WholeWords(side.move.name, body, minLines = moveLines)
                    TypeChip(side.move.type, size = ChipSize.Full)
                    Spacer(Modifier.height(0.dp)) // 8dp, so the chip's shadow stays clear of the item tile
                    Row(horizontalArrangement = Arrangement.spacedBy(ITEM_GAP), verticalAlignment = Alignment.CenterVertically) {
                        side.itemId?.let { ItemTile(it, side.species.types.takeIf { side.species.isMega }, size = ITEM_TILE) } ?: Spacer(Modifier.height(ITEM_TILE))
                        WholeWords(side.itemName, body, Modifier.weight(1f), minLines = itemLines)
                    }
                }
                Spacer(Modifier.height(0.dp)) // 8dp to the numbers, which belong together
                MiniHpBar(side.damage)
                WholeWords(side.range, MaterialTheme.pokiType.numberDense.copy(fontWeight = FontWeight.Medium))
                KoVerdictBadge(side.badge, side.kind, compact = true, hits = side.ko?.hits)
            }
        }
    }
}

private val ITEM_TILE = 24.dp
private val ITEM_GAP = 6.dp

/** The result card's HP bar in small: green is left for sure, hatched yellow is the roll range, the rest is gone. */
@Composable
private fun MiniHpBar(r: MoveDamage) {
    val seg = hpSegments(r)
    val safe = HpBarColors.HpLeft
    val hatch = HpBarColors.RollA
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
            Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = spoken },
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
private fun WholeWords(text: String, style: TextStyle, modifier: Modifier = Modifier, minLines: Int = 1) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val widest = remember(text, style, measurer) { nameWords(text).maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } }
        val scale = wordScale(widest, constraints.maxWidth)
        Text(breakAfterHyphen(text), style = if (scale == 1f) style else style.copy(fontSize = style.fontSize * scale), minLines = minLines)
    }
}

@Composable
private fun IconLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) =
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(icon, null)
        Text(text, style = MaterialTheme.pokiType.body)
    }

private const val LABEL_WEIGHT = 0.8f

/**
 * Only what differs, A beside B. [wide]: label, A and B in three columns; else each label sits above its two values, in the same
 * halves as the columns above. Past [COMPARE_ROWS_SHOWN] rows the rest waits behind a row.
 */
@Composable
private fun DiffTable(rows: List<DiffRow>, wide: Boolean) {
    val body = MaterialTheme.pokiType.body
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var all by rememberSaveable { mutableStateOf(false) }
    val folds = rows.size > COMPARE_ROWS_SHOWN
    val title: @Composable (Modifier) -> Unit = { Text("What's different", it, style = body, fontWeight = FontWeight.Medium) }
    val gap = Arrangement.spacedBy(Rhythm.block)
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        Column(Modifier.clearAndSetSemantics { heading(); contentDescription = "What's different" }, verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
            title(Modifier) // its own line: beside the badges it would wrap in the narrow label column
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                if (wide) Spacer(Modifier.weight(LABEL_WEIGHT))
                Row(Modifier.weight(1f)) { SideBadge("A") }
                Row(Modifier.weight(1f)) { SideBadge("B") }
            }
        }
        (if (all || !folds) rows else rows.take(COMPARE_ROWS_SHOWN)).forEach { r ->
            PixelDivider()
            Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = diffSpoken(r) }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (!wide) Text(r.label, style = body, color = muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = gap, verticalAlignment = if (wide) Alignment.CenterVertically else Alignment.Top) {
                    if (wide) Text(r.label, Modifier.weight(LABEL_WEIGHT), style = body, color = muted)
                    DiffCellView(r.a, Modifier.weight(1f))
                    DiffCellView(r.b, Modifier.weight(1f))
                }
            }
        }
        if (folds) ExpandRow(if (all) "Show fewer" else "Show all differences", all, { all = !all }, "the differences", trailing = if (all) null else "${rows.size - COMPARE_ROWS_SHOWN} more")
    }
}

/** Small art beside the words, a Pokémon's sprite above its name; chips and arrows below. */
@Composable
private fun DiffCellView(cell: DiffCell, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        cell.species?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.row, contentDescription = null) }
        Row(horizontalArrangement = Arrangement.spacedBy(ITEM_GAP), verticalAlignment = Alignment.CenterVertically) {
            cell.itemId?.let { ItemTile(it, cell.megaTypes, size = ITEM_TILE) }
            cell.status?.takeIf { it != Status.NONE }?.let { StatusIcon(it) }
            WholeWords(cell.text, MaterialTheme.pokiType.body, Modifier.weight(1f))
        }
        cell.moveType?.let { TypeChip(it, size = ChipSize.Full) }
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

@Preview(showBackground = true, widthDp = 411) @Composable private fun Compare411Light() =
    PokiHelpTheme(darkTheme = false) { Surface { CompareCardContent(previewCompare, object : CalcActions {}) } }
@Preview(showBackground = true, widthDp = 360) @Composable private fun Compare360Light() =
    PokiHelpTheme(darkTheme = false) { Surface { CompareCardContent(previewCompare, object : CalcActions {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF1B1B1F) @Composable private fun Compare320Dark() =
    PokiHelpTheme(darkTheme = true) { Surface { CompareCardContent(previewCompare, object : CalcActions {}) } }
