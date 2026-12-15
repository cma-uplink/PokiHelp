package app.pokihelp.feature.typechart

import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.components.groupsShowSymbols
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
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
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelNumber
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.CheckBadge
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

/** Matrix cell side; the cells touch, so any tap lands on one. The quick lookup above gives the same answers with 48dp targets. */
private val CELL = 40.dp
private val AXIS_W = 48.dp
private val AXIS_H = 40.dp
/** The pinned readout is one fixed line, so a trace never moves the rows and landscape keeps room for the matrix. */
private val READOUT_H = 40.dp
/** Axis and tile labels: 12sp (labels, not body text). */
private const val LABEL_STEP = 12f / LabelSp
private val LINE = 1.dp
private val TILE_H = 40.dp
private val TILE_PAD = 6.dp
/** A result row's badge (44dp, a little more for "×½") and gap, beside its chips. */
private val RESULT_INSET = 60.dp
/** Symbols over a name in the 40dp tiles and axes: at most 16dp drawn, over a 12sp label that stops growing at 1.15x. */
private val TILE_SYMBOL = 14.dp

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
    val pan = rememberScrollState() // shared by the column axis and every row, so they pan as one
    val wide = LocalWidthClass.current != WidthClass.Compact
    val gap = Modifier.padding(bottom = Spacing.md)
    LazyColumn(
        modifier.fillMaxSize(),
        // No top padding: the sticky header pins at the very top, so no strip of rows shows above it.
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
    ) {
        item(key = "mode") {
            Row(Modifier.padding(top = Spacing.md, bottom = Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SegmentedControl(listOf("Defending", "Attacking"), if (attackingMode) 1 else 0, { onMode(it == 1) }, Modifier.weight(1f))
                HelpButton(TypeChartHelp)
            }
        }
        item(key = "lookup") {
            val picked = if (attackingMode) listOfNotNull(attacking) else defending
            if (wide) {
                Row(gap, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    TypeGrid(picked, attackingMode, onPick, Modifier.weight(1f))
                    ResultsCard(chart, attackingMode, picked, Modifier.weight(1f))
                }
            } else {
                Column(gap, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    TypeGrid(picked, attackingMode, onPick, Modifier)
                    ResultsCard(chart, attackingMode, picked, Modifier)
                }
            }
        }
        item(key = "matrix-title") {
            Column(Modifier.padding(top = Spacing.sm)) {
                SectionHeader("Full chart", icon = VoxelIcons.types)
                Text(
                    "Rows attack, columns defend. Tap a cell, row or column to trace it.",
                    style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        stickyHeader(key = "matrix-head") { MatrixHead(chart, row, col, pan, onTrace) }
        items(ALL_TYPES.size, key = { "row-$it" }) { r -> MatrixRow(chart, r, row, col, pan, onTrace) }
        item(key = "legend") { Legend(Modifier.padding(top = Spacing.md)) }
    }
}

/** The quick-lookup picker: type tiles in as many columns as the widest name allows. Picked tiles are full colour, pressed in, with a check. */
@Composable
private fun TypeGrid(picked: List<String>, attackingMode: Boolean, onPick: (String) -> Unit, modifier: Modifier) {
    val style = MaterialTheme.pokiType.label.scaledBy(LABEL_STEP)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(style, density) { ALL_TYPES.maxOf { measurer.measure(it.uppercase(), style, softWrap = false).size.width } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            if (attackingMode) "Pick the attacking type" else "Pick up to 2 defending types",
            style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tile = with(density) { widest.toDp() } + TILE_PAD * 2
            val cols = gridColumns(maxWidth.value, tile.value, Spacing.sm.value)
            Column {
                ALL_TYPES.chunked(cols).forEach { chunk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        chunk.forEach { t -> TypeTile(t, t in picked, attackingMode, style, Modifier.weight(1f)) { onPick(t) } }
                        repeat(cols - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeTile(type: String, on: Boolean, single: Boolean, style: TextStyle, modifier: Modifier, onClick: () -> Unit) {
    val tc = LocalPokiTypeColors.current[type]
    val ink = if (on) tc.onChip else tc.onTint
    PixelSurface(
        // Single pick (Attacking) reads as a radio button, multi pick as a checkbox.
        if (single) modifier.semantics { selected = on } else modifier, shape = PixelShapes.c2, color = if (on) tc.chip else tc.tint, contentColor = ink,
        border = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
        shadow = 2.dp, pressed = on, onClick = onClick, role = if (single) Role.RadioButton else Role.Checkbox, tileHeight = TILE_H,
        toggleState = if (single) null else ToggleableState(on), glow = on, feedback = Feedback.Select,
    ) {
        // The symbol sits over the name, so the columns stay as wide as the names alone need.
        Column(Modifier.align(Alignment.Center).padding(horizontal = TILE_PAD), horizontalAlignment = Alignment.CenterHorizontally) {
            TypeIcon(type, size = TILE_SYMBOL)
            Text(type.uppercase(), Modifier.semantics { contentDescription = type }, style = style, color = ink, softWrap = false, maxLines = 1)
        }
        if (on) CheckBadge()
    }
}

/** One card of result rows (×4 / ×2 / ½ / ¼ / ×0): badge, word and count, then the types. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultsCard(chart: TypeChart, attackingMode: Boolean, picked: List<String>, modifier: Modifier) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelCard(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        TypeChipFlow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }, gap = Spacing.sm, lineGap = Spacing.xs) {
            Text(if (attackingMode) "Damage dealt by" else "Damage taken by", style = t.cardTitle)
            picked.forEach { TypeChip(it, size = ChipSize.Sm) }
        }
        if (picked.isEmpty()) {
            Text(if (attackingMode) "Pick a type to see what it hits hard." else "Pick one or two types to see what hurts them.", style = t.body, color = muted)
        } else {
            val groups = if (attackingMode) attackingGroups(chart, picked[0]) else defendingGroups(chart, picked)
            BoxWithConstraints {
                val symbols = groupsShowSymbols(groups.map { it.second }, maxWidth - RESULT_INSET) // the same in every row
                Column(verticalArrangement = Arrangement.spacedBy(Dense.cardGap)) {
                    groups.forEachIndexed { i, (m, types) ->
                        if (i > 0) DashedDivider()
                        ResultRow(m, if (attackingMode) attackWord(m) else defendWord(m), types, symbols)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultRow(m: Double, word: String, types: List<String>, symbols: Boolean) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
) {
    MultiplierBadge(m)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text("$word · ${types.size}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TypeChipFlow {
            types.forEach { TypeChip(it, size = ChipSize.Sm, symbol = symbols) }
        }
    }
}

/** Sticky: one fixed line of what the trace shows (the full text goes to TalkBack), then the defending axis (pans with the rows). */
@Composable
private fun MatrixHead(chart: TypeChart, row: Int, col: Int, pan: ScrollState, onTrace: (Int, Int) -> Unit) {
    val t = MaterialTheme.pokiType
    val full = traceText(chart, row, col)
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().height(READOUT_H).clearAndSetSemantics { contentDescription = full; liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row >= 0 && col >= 0) {
                val m = multiplier(chart, ALL_TYPES[row], listOf(ALL_TYPES[col]))
                TypeChip(ALL_TYPES[row], size = ChipSize.Sm, symbol = false) // the axes show both symbols; the words need this line
                Text("→", style = t.body)
                TypeChip(ALL_TYPES[col], size = ChipSize.Sm, symbol = false)
                MultiplierBadge(m, small = true)
                Text(attackWord(m), Modifier.weight(1f, fill = false), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Text(
                    full, Modifier.weight(1f, fill = false), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (row < 0 && col < 0) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                )
            }
        }
        Row(Modifier.background(MaterialTheme.colorScheme.outlineVariant)) {
            Spacer(Modifier.size(AXIS_W + LINE, AXIS_H))
            Row(Modifier.horizontalScroll(pan), horizontalArrangement = Arrangement.spacedBy(LINE)) {
                ALL_TYPES.forEachIndexed { i, type -> AxisTile(type, "defending", i == col, Modifier.size(CELL, AXIS_H)) { onTrace(-1, i) } }
            }
        }
    }
}

/** One matrix row. TalkBack gets one summary per row (with a trace action) instead of 18 cells and a scroll container. */
@Composable
private fun MatrixRow(chart: TypeChart, r: Int, row: Int, col: Int, pan: ScrollState, onTrace: (Int, Int) -> Unit) {
    val atk = ALL_TYPES[r]
    val tracing = row >= 0 || col >= 0
    val spoken = remember(chart, atk) { rowSpoken(chart, atk) }
    val fire = rememberFeedback()
    Row(
        Modifier.background(MaterialTheme.colorScheme.outlineVariant).padding(top = LINE).clearAndSetSemantics {
            contentDescription = spoken
            selected = r == row
            onClick("Trace this row") { onTrace(r, -1); true }
        },
    ) {
        AxisTile(atk, "attacking", r == row, Modifier.size(AXIS_W, CELL)) { onTrace(r, -1) }
        Spacer(Modifier.width(LINE))
        Row(Modifier.horizontalScroll(pan), horizontalArrangement = Arrangement.spacedBy(LINE)) {
            ALL_TYPES.forEachIndexed { c, def ->
                Cell(multiplier(chart, atk, listOf(def)), dim = tracing && r != row && c != col, picked = r == row && c == col) { fire(Feedback.Select); onTrace(r, c) }
            }
        }
    }
}

/** A type-coloured axis label: the type's symbol over "FIR", its full name spoken; a primary frame while its row or column is traced. */
@Composable
private fun AxisTile(type: String, role: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tc = LocalPokiTypeColors.current[type]
    val fire = rememberFeedback()
    Box(
        modifier.background(tc.chip).then(if (on) Modifier.border(2.dp, MaterialTheme.colorScheme.primary) else Modifier)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { fire(Feedback.Select); onClick() }
            .semantics { contentDescription = "$type $role"; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            TypeIcon(type, size = TILE_SYMBOL)
            Text(typeAbbr(type), style = MaterialTheme.pokiType.label.scaledBy(LABEL_STEP), color = tc.onChip, softWrap = false, maxLines = 1)
        }
    }
}

/** One matrix cell: multiplier colour and numeral ("2", "½", "0"; blank for ×1); dimmed when the trace is elsewhere. Its row speaks for it. */
@Composable
private fun Cell(m: Double, dim: Boolean, picked: Boolean, onClick: () -> Unit) {
    val (bg, fg) = multiplierColors(m)
    val scrim = MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
    Box(
        Modifier.size(CELL).background(bg)
            .drawWithContent { drawContent(); if (dim) drawRect(scrim) }
            .then(if (picked) Modifier.border(2.dp, MaterialTheme.colorScheme.primary) else Modifier)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (m != 1.0) PixelNumber(cellText(m), fg, capHeight = 10.sp)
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
