package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.dex.StatRow
import app.pokihelp.feature.dex.segments
import app.pokihelp.feature.dex.spHelp
import app.pokihelp.feature.dex.statName
import app.pokihelp.feature.ranked.OneLineText

/*
 * The slot editor's Stat Points (owner, 2026-12-26: "large and heavy and unprofessional"): the compact look. The six stats sit
 * in two columns of 48 dp tiles (HP, Atk, Def | SpA, SpD, Spe: each attack beside its special twin), each one line of name,
 * base, level-50 value with the nature's ▲/▼ and the SP it holds ("+12"), over a thin flat bar. A tap selects a tile (its name
 * turns into the selection's ink chip with the notch) and the one slim editor under the grid edits that stat. The column heads
 * and the bar key moved behind the "?" by the title ([statPointsHelp]).
 */

/** Grid rows, top to bottom: each row is (left column, right column). */
internal val STAT_GRID = listOf(Stat.HP to Stat.SPA, Stat.ATK to Stat.SPD, Stat.DEF to Stat.SPE)

/** Test tag of the slot editor's Stat Points card (height checks). */
internal const val STAT_POINTS_CARD_TAG = "statPointsCard"

private val TILE_GAP = 12.dp
private val TILE_PAD = 4.dp
private val PART_GAP = 4.dp
private val CHIP_PAD = 4.dp

/**
 * The tile line's widths, worst case, for [tileWidth] at the current font: the name chip, then the base when it fits. Narrow
 * screens at large text drop the base first (the Pokémon page keeps it), never the level-50 value or its SP.
 */
internal fun statTileShowsBase(tileWidth: Dp, name: Dp, base: Dp, value: Dp, sp: Dp): Boolean =
    name + base + value + sp + PART_GAP * 3 + TILE_PAD * 2 <= tileWidth

/** "54/66 SP": what is spent of the budget, short enough to sit by the title and the "?". */
internal fun spCount(total: Int, maxTotal: Int): String = "$total/$maxTotal SP"

/** [spCount] aloud. */
internal fun spCountSpoken(total: Int, maxTotal: Int): String = "$total of $maxTotal Stat Points spent"

/** "+12" by the level-50 value: the SP a stat holds; nothing at 0. */
internal fun spTag(sp: Int): String = if (sp > 0) "+$sp" else ""

/**
 * What the Stat Points "?" opens: the budget rule, what a tile shows (base, bar, level-50 value, "+SP"), the bar key in words
 * (the always-open key is gone), and how to edit; the worked example is the Pokémon page's ([spHelp]).
 */
internal fun statPointsHelp(maxPerStat: Int, maxTotal: Int): HelpTopic = HelpTopic(
    "Stat Points",
    listOf(
        "Champions' version of EVs: $maxTotal SP to spend, up to $maxPerStat in one stat.",
        "Each stat shows its base, then its value at level 50, as in Champions battles. +12 is the SP it holds.",
        "The bar: teal is the stat, green what its Stat Points add, amber what a +10% nature adds, faint red what a −10% nature takes.",
        "▲ and ▼ mark the stats the nature raises and lowers.",
        "Tap a stat to edit it: drag the slider, step with − and +, or type a number.",
    ),
    spHelp(maxPerStat, maxTotal).example,
)

/** The title's trailing: the SP count and the "?" with the column heads and the bar key. */
@Composable
internal fun StatPointsTrailing(total: Int, maxTotal: Int, maxPerStat: Int) {
    Text(
        spCount(total, maxTotal), Modifier.semantics { contentDescription = spCountSpoken(total, maxTotal) },
        style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
    )
    HelpButton(statPointsHelp(maxPerStat, maxTotal), boxed = false)
}

/**
 * The slot editor's stat grid: [rows] as tiles (see the file note), [sp] for each tile's "+SP", the [active] tile selected, and
 * [editor] (its compact SP slider) under the grid. TalkBack reads the tiles in stat order (HP to Speed), not row by row.
 */
@Composable
internal fun SlotStatBlock(rows: List<StatRow>, sp: Stats, active: Stat, onActive: (Stat) -> Unit, editor: @Composable (Stat) -> Unit) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun width(text: String, style: TextStyle): Dp = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
    val nameStyle = t.body.copy(fontWeight = FontWeight.SemiBold)
    val valueStyle = t.numberDense.copy(fontWeight = FontWeight.Bold)
    val byStat = rows.associateBy { it.stat }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tileWidth = (maxWidth - TILE_GAP) / 2
        // Fixed columns, so the numbers line up down each column whatever the stat.
        val nameW = remember(nameStyle, density) { Stat.entries.maxOf { width(it.short, nameStyle) } + CHIP_PAD * 2 }
        val spW = remember(t.caption, density) { width("+32", t.caption) }
        val valueW = remember(valueStyle, density) { width("\u25B2888", valueStyle) }
        val baseW = remember(t.caption, density) { width("888", t.caption) }
        val showBase = statTileShowsBase(tileWidth, nameW, baseW, valueW, spW)
        Column(Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
            STAT_GRID.forEach { (left, right) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    listOf(left, right).forEach { stat ->
                        val row = byStat[stat] ?: return@forEach
                        StatTile(row, sp[stat], stat == active, StatTileColumns(nameW, if (showBase) baseW else null, valueW, spW), Modifier.weight(1f)) { onActive(stat) }
                    }
                }
            }
            Box(Modifier.padding(top = 2.dp).semantics { traversalIndex = Stat.entries.size.toFloat() }) { editor(active) }
        }
    }
}

/** A tile's fixed widths: name chip, base (null: dropped), value, SP. */
private data class StatTileColumns(val name: Dp, val base: Dp?, val value: Dp, val sp: Dp)

/** What a stat row says: its numbers. How to edit it is the click label ([EDIT_STAT_POINTS]), not words in the description. */
internal fun statRowSpoken(row: StatRow, active: Boolean): String {
    val raised = row.value > row.withSp
    val lowered = row.value < row.withSp
    val note = (if (row.value > row.zeroSp) ", raised from ${row.zeroSp}" else if (row.value < row.zeroSp) ", lowered from ${row.zeroSp}" else "") +
        (if (raised) ", nature raises it" else if (lowered) ", nature lowers it" else "")
    return "${statName(row.stat)} ${row.value}, base ${row.base}$note"
}

/** A tile aloud: [statRowSpoken], then the SP it holds. */
internal fun statTileSpoken(row: StatRow, sp: Int, active: Boolean): String =
    statRowSpoken(row, active) + if (sp > 0) ", $sp Stat Points" else ""

/** TalkBack: "double-tap to edit its Stat Points" on a stat row that is not the open one. */
internal const val EDIT_STAT_POINTS = "edit its Stat Points"

@Composable
private fun StatTile(row: StatRow, sp: Int, active: Boolean, cols: StatTileColumns, modifier: Modifier, onClick: () -> Unit) {
    val raised = row.value > row.withSp
    val lowered = row.value < row.withSp
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val numberColor = when {
        raised -> MaterialTheme.pokiColors.warning
        lowered -> c.error
        else -> c.onSurface
    }
    val spoken = statTileSpoken(row, sp, active)
    Column(
        modifier.heightIn(min = 48.dp)
            .selectable(active, role = Role.Tab, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken; selected = active; role = Role.Tab
                traversalIndex = row.stat.ordinal.toFloat()
                onClick(if (active) null else EDIT_STAT_POINTS) { onClick(); true }
            }
            .padding(horizontal = TILE_PAD),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PART_GAP)) {
            // Selected: the name is the selection's ink chip with its notch (UI audit A1), so the tile's bar keeps its colours.
            Box(
                Modifier.width(cols.name).then(if (active) Modifier.background(pick.fill, PixelShapes.c2) else Modifier).padding(horizontal = CHIP_PAD, vertical = 1.dp),
            ) {
                OneLineText(row.stat.short, style = t.body.copy(fontWeight = FontWeight.SemiBold), color = if (active) pick.content else c.onSurface)
                if (active) SelectedNotch(pick.notch, inset = 1.dp)
            }
            if (cols.base != null) OneLineText("${row.base}", Modifier.width(cols.base), style = t.caption, color = c.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            val shown = buildAnnotatedString {
                if (raised || lowered) withStyle(SpanStyle(fontSize = t.numberDense.fontSize * 0.7f)) { append(if (raised) "\u25B2" else "\u25BC") }
                append("${row.value}")
            }
            OneLineText(shown, Modifier.width(cols.value), style = t.numberDense.copy(fontWeight = FontWeight.Bold), color = numberColor, textAlign = TextAlign.End)
            OneLineText(spTag(sp), Modifier.width(cols.sp), style = t.caption, color = c.onSurfaceVariant, textAlign = TextAlign.End)
        }
        StatBar(row.segments(), Modifier.padding(top = 4.dp), height = 4.dp)
    }
}
