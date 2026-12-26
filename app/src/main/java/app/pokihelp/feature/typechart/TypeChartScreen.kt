package app.pokihelp.feature.typechart

import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.components.groupsShowSymbols
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.CheckBadge
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.selection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier

val TypeChartHelp = HelpTopic(
    "Type chart",
    listOf(
        "Defending: pick one or two types to see what hits them hard and what they shrug off.",
        "Attacking: pick one type to see what it hits hard.",
        "The full chart shows every pairing: rows attack, columns defend. Tap a cell, row or column to trace it.",
    ),
    "Dragon + Ground (Garchomp) takes ×4 from Ice and ×0 from Electric.",
)

/** The pinned readout is at least one line, so a trace rarely moves the rows and landscape keeps room for the matrix. */
private val READOUT_H = 40.dp
private val LINE = 1.dp
private val TILE_H = 48.dp
private val TILE_PAD = 6.dp
private val GRID_GAP = 4.dp
/** A result row's badge (44dp, a little more for "×½") and gap, beside its chips. */
private val RESULT_INSET = 60.dp

/** Type chart sub-screen. Picks and the traced row/column survive rotation. */
@Composable
fun TypeChartScreen(chart: TypeChart, modifier: Modifier = Modifier) {
    var attackingMode by rememberSaveable { mutableStateOf(false) }
    var defending by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var attacking by rememberSaveable { mutableStateOf<String?>(null) }
    var row by rememberSaveable { mutableIntStateOf(-1) }
    var col by rememberSaveable { mutableIntStateOf(-1) }
    TypeChartContent(
        chart, attackingMode, defending, attacking, row, col,
        onMode = { attackingMode = it },
        onPick = { t -> if (attackingMode) attacking = toggleAttacking(attacking, t) else defending = toggleDefending(defending, t) },
        // Tapping what is already traced clears it.
        onTrace = { r, c -> if (r == row && c == col) { row = -1; col = -1 } else { row = r; col = c } },
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TypeChartContent(
    chart: TypeChart, attackingMode: Boolean, defending: List<String>, attacking: String?, row: Int, col: Int,
    onMode: (Boolean) -> Unit, onPick: (String) -> Unit, onTrace: (Int, Int) -> Unit, modifier: Modifier = Modifier,
) {
    val wide = LocalWidthClass.current != WidthClass.Compact
    HelpInTopBar(TypeChartHelp)
    BoxWithConstraints(modifier.fillMaxSize()) {
    // 18 types plus the axis column share the width: no sideways scroll.
    val cell = matrixCellDp(maxWidth.value - 2 * screenPadding().value).dp
    LazyColumn(
        Modifier.fillMaxSize(),
        // No top padding: the sticky header pins at the very top, so no strip of rows shows above it.
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
    ) {
        item(key = "mode") {
            Row(Modifier.padding(top = Spacing.sm, bottom = Spacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SegmentedControl(listOf("Defending", "Attacking"), if (attackingMode) 1 else 0, { onMode(it == 1) }, Modifier.weight(1f))
            }
        }
        item(key = "lookup") {
            val picked = if (attackingMode) listOfNotNull(attacking) else defending
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    TypeGrid(picked, attackingMode, onPick, Modifier.weight(1f))
                    ResultsCard(chart, attackingMode, picked, Modifier.weight(1f))
                }
            } else {
                // Results first: the answer sits under the segmented control, the picker below it.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResultsCard(chart, attackingMode, picked, Modifier)
                    TypeGrid(picked, attackingMode, onPick, Modifier)
                }
            }
        }
        item(key = "matrix-title") {
            Column(Modifier.padding(top = Rhythm.section)) {
                SectionHeader("Full chart")
                Text(
                    "Rows attack, columns defend. Tap a cell, row or column to trace it.",
                    style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        stickyHeader(key = "matrix-head") { MatrixHead(chart, row, col, cell, onTrace) }
        items(ALL_TYPES.size, key = { "row-$it" }) { r -> MatrixRow(chart, r, row, col, cell, onTrace) }
        item(key = "legend") { Legend(Modifier.padding(top = Rhythm.block)) }
    }
    }
}

/** The quick-lookup picker: type tiles in as many columns as the widest name allows. Picked tiles are full colour, pressed in, with a check. */
@Composable
private fun TypeGrid(picked: List<String>, attackingMode: Boolean, onPick: (String) -> Unit, modifier: Modifier) {
    val style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.02).em)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(style, density) { ALL_TYPES.maxOf { measurer.measure(it, style, softWrap = false).size.width } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            if (attackingMode) "Pick the attacking type" else "Pick up to 2 defending types",
            style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val layout = typePickerLayout(maxWidth.value, with(density) { widest.toDp() }.value, GRID_GAP.value)
            val cols = layout.columns
            Column(verticalArrangement = Arrangement.spacedBy(GRID_GAP)) {
                ALL_TYPES.chunked(cols).forEach { chunk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GRID_GAP)) {
                        chunk.forEach { t -> TypeTile(t, t in picked, attackingMode, layout.stacked, style, Modifier.weight(1f)) { onPick(t) } }
                        repeat(cols - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeTile(type: String, on: Boolean, single: Boolean, stacked: Boolean, style: TextStyle, modifier: Modifier, onClick: () -> Unit) {
    val tc = LocalPokiTypeColors.current[type]
    val ink = if (on) tc.onChip else tc.onTint
    PixelSurface(
        // Single pick (Attacking) reads as a radio button, multi pick as a checkbox.
        if (single) modifier.semantics { selected = on } else modifier, shape = PixelShapes.c4, color = if (on) tc.chip else tc.tint, contentColor = ink,
        border = MaterialTheme.colorScheme.outline,
        shadow = 2.dp, pressed = on, onClick = onClick, role = if (single) Role.RadioButton else Role.Checkbox, tileHeight = TILE_H,
        toggleState = if (single) null else ToggleableState(on), feedback = Feedback.Select,
    ) {
        val name: @Composable () -> Unit = {
            // Shrinks to 80% in steps when the name overshoots, then ends in an ellipsis: never clipped.
            var step by remember(type, style) { mutableIntStateOf(0) }
            Text(
                type, Modifier.semantics { contentDescription = type }, style = style.scaledBy(1f - 0.05f * step), color = ink, softWrap = false, maxLines = 1,
                overflow = TextOverflow.Ellipsis, onTextLayout = { if (it.hasVisualOverflow && step < 4) step++ },
            )
        }
        if (stacked) {
            Column(Modifier.align(Alignment.Center).padding(horizontal = TILE_PAD), horizontalAlignment = Alignment.CenterHorizontally) {
                TypeIcon(type, size = 16.dp)
                name()
            }
        } else {
            Row(Modifier.align(Alignment.Center).padding(horizontal = TILE_PAD), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TypeIcon(type, size = 16.dp)
                name()
            }
        }
        if (on) {
            // UI audit A1: the type keeps its own colour; the chosen tile gets the selection ink edge and check, never gold.
            Box(Modifier.matchParentSize().pixelBorder(width = 2.dp, color = MaterialTheme.selection.fill, shape = PixelShapes.c4))
            CheckBadge()
        }
    }
}

/** One card of result rows (×4 / ×2 / ½ / ¼ / ×0): badge, word and count, then the types. */
@Composable
private fun ResultsCard(chart: TypeChart, attackingMode: Boolean, picked: List<String>, modifier: Modifier) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelCard(
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        kind = CardKind.Hero, band = MaterialTheme.colorScheme.outlineVariant,
    ) {
        TypeChipFlow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }, gap = Spacing.sm, lineGap = Spacing.xs) {
            Text(if (attackingMode) "Damage dealt by" else "Damage taken by", style = t.cardTitle)
            picked.forEach { TypeChip(it, size = ChipSize.Full) }
        }
        if (picked.isEmpty()) {
            Text(if (attackingMode) "Pick a type to see what it hits hard." else "Pick one or two types to see what hurts them.", style = t.body, color = muted)
        } else {
            val groups = if (attackingMode) attackingGroups(chart, picked[0]) else defendingGroups(chart, picked)
            BoxWithConstraints {
                val symbols = groupsShowSymbols(groups.map { it.second }, maxWidth - RESULT_INSET) // the same in every row
                Column(verticalArrangement = Arrangement.spacedBy(Dense.cardGap)) {
                    groups.forEachIndexed { i, (m, types) ->
                        if (i > 0) PixelDivider()
                        ResultRow(m, if (attackingMode) attackWord(m) else defendWord(m), types, symbols)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(m: Double, word: String, types: List<String>, symbols: Boolean) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
) {
    MultiplierBadge(m)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text("$word · ${types.size}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TypeChipFlow {
            types.forEach { TypeChip(it, size = ChipSize.Full, symbol = symbols) }
        }
    }
}

/** Sticky: the readout (full text goes to TalkBack), then the defending axis, one cell per type. */
@Composable
private fun MatrixHead(chart: TypeChart, row: Int, col: Int, cell: Dp, onTrace: (Int, Int) -> Unit) {
    val t = MaterialTheme.pokiType
    val full = traceText(chart, row, col)
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = READOUT_H).clearAndSetSemantics { contentDescription = full; liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row >= 0 && col >= 0) {
                val m = multiplier(chart, ALL_TYPES[row], listOf(ALL_TYPES[col]))
                TypeChip(ALL_TYPES[row], size = ChipSize.Full, symbol = false) // the axes show both symbols; the words need this line
                Text("→", style = t.body)
                TypeChip(ALL_TYPES[col], size = ChipSize.Full, symbol = false)
                MultiplierBadge(m, small = true)
                Text(attackWord(m), Modifier.weight(1f, fill = false), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Text(
                    full, Modifier.weight(1f, fill = false), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (row < 0 && col < 0) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                )
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Row(Modifier.width(cell * 19).tableEdge(MaterialTheme.colorScheme.outline, top = true, bottom = false)) {
                Spacer(Modifier.width(cell).heightIn(min = 24.dp)) // the corner
                ALL_TYPES.forEachIndexed { i, type -> AxisTile(type, "defending", i == col, Modifier.width(cell).heightIn(min = 24.dp)) { onTrace(-1, i) } }
            }
        }
    }
}

/** One matrix row. TalkBack gets one summary per row (with a trace action) instead of 18 cells. */
@Composable
private fun MatrixRow(chart: TypeChart, r: Int, row: Int, col: Int, cell: Dp, onTrace: (Int, Int) -> Unit) {
    val atk = ALL_TYPES[r]
    val tracing = row >= 0 || col >= 0
    val spoken = remember(chart, atk) { rowSpoken(chart, atk) }
    val fire = rememberFeedback()
    Box(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = spoken
            selected = r == row
            onClick("Trace this row") { onTrace(r, -1); true }
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        // One tall cell at 1.3× makes the whole row tall: the children fill the Row's intrinsic height.
        Row(Modifier.width(cell * 19).height(IntrinsicSize.Min).tableEdge(MaterialTheme.colorScheme.outline, top = false, bottom = r == ALL_TYPES.lastIndex)) {
            AxisTile(atk, "attacking", r == row, Modifier.width(cell).fillMaxHeight()) { onTrace(r, -1) }
            ALL_TYPES.forEachIndexed { c, def ->
                Cell(
                    multiplier(chart, atk, listOf(def)), dim = tracing && r != row && c != col, picked = r == row && c == col,
                    modifier = Modifier.width(cell).heightIn(min = 21.dp).fillMaxHeight(),
                ) { fire(Feedback.Select); onTrace(r, c) }
            }
        }
    }
}

/** A 1dp [color] frame (over the content) on the table's sides (and top or bottom when asked). Symmetric, so it needs no RTL mirror. */
private fun Modifier.tableEdge(color: Color, top: Boolean, bottom: Boolean): Modifier = drawWithContent {
    drawContent() // drawn after the opaque cells, so the frame stays visible
    val w = LINE.toPx()
    drawRect(color, Offset.Zero, Size(w, size.height))
    drawRect(color, Offset(size.width - w, 0f), Size(w, size.height))
    if (top) drawRect(color, Offset.Zero, Size(size.width, w))
    if (bottom) drawRect(color, Offset(0f, size.height - w), Size(size.width, w))
}

/** A type-coloured axis label: the type's symbol, its full name spoken; a selection-ink frame while its row or column is traced. */
@Composable
private fun AxisTile(type: String, role: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tc = LocalPokiTypeColors.current[type]
    val fire = rememberFeedback()
    Box(
        modifier.background(tc.chip).then(if (on) Modifier.border(2.dp, MaterialTheme.selection.fill) else Modifier)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { fire(Feedback.Select); onClick() }
            .semantics { contentDescription = "$type $role"; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        TypeIcon(type, size = 14.dp)
    }
}

/** One matrix cell: multiplier colour and numeral ("2", "½", "0"; blank for ×1); dimmed when the trace is elsewhere. Its row speaks for it. */
@Composable
private fun Cell(m: Double, dim: Boolean, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val (bg, fg) = multiplierColors(m)
    val scrim = MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
    val line = MaterialTheme.colorScheme.outlineVariant
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier.background(bg)
            .drawWithContent {
                drawContent()
                if (dim) drawRect(scrim)
                // End and bottom hairlines; the end edge mirrors in RTL.
                val w = LINE.toPx()
                drawRect(line, Offset(if (rtl) 0f else size.width - w, 0f), Size(w, size.height))
                drawRect(line, Offset(0f, size.height - w), Size(size.width, w))
            }
            .then(if (picked) Modifier.border(2.dp, MaterialTheme.selection.fill) else Modifier)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (m != 1.0) Text(cellText(m), style = MaterialTheme.pokiType.numberDense.copy(fontSize = 12.sp, lineHeight = 14.sp), color = fg, maxLines = 1, softWrap = false)
    }
}

private fun cellText(m: Double): String = when (m) { 0.5 -> "½"; 0.25 -> "¼"; else -> m.toInt().toString() }

/** What each colour means, with the same badges as the results. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(modifier: Modifier) = FlowRow(
    modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    listOf(2.0 to "Super effective", 0.5 to "Not very effective", 0.0 to "No effect", 1.0 to "Neutral (blank)").forEach { (m, word) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            MultiplierBadge(m, small = true)
            Text(word, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Preview-only chart: two rows are enough to show the groups.
private val previewChart: TypeChart = mapOf("Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0), "Electric" to mapOf("Ground" to 0.0))

@Preview(showBackground = true, heightDp = 1400) @Composable private fun TypeChartDefendingLight() = PokiHelpTheme(darkTheme = false) {
    Surface { TypeChartContent(previewChart, false, listOf("Dragon", "Ground"), null, 3, 4, {}, {}, { _, _ -> }) }
}
@Preview(showBackground = true, heightDp = 1400, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun TypeChartEmptyDarkNarrow() =
    PokiHelpTheme(darkTheme = true) { Surface { TypeChartContent(previewChart, true, emptyList(), null, -1, -1, {}, {}, { _, _ -> }) } }
