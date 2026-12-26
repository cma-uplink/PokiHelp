package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.statusIcon
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.widthIn
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.background
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelNumber
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.isRoomyWindow
import app.pokihelp.core.designsystem.components.chipSymbolWidth
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.calc.SpeciesPickerSheet
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.statName

/**
 * Compare [aId] with [bId]. Swap and Change act in place, so Back always returns to the screen that opened it. Item 23: [bId] null
 * (Compare from the peek card) leaves side B empty, with the Pokémon search right under the header; a pick there fills it.
 */
@Composable
fun CompareScreen(data: GameData, aId: String, bId: String?, modifier: Modifier = Modifier) {
    var a by rememberSaveable { mutableStateOf<String?>(aId) }
    var b by rememberSaveable { mutableStateOf(bId) }
    var picking by rememberSaveable { mutableStateOf<CompareSide?>(null) }
    val sa = a?.let { data.speciesById[it] }
    val sb = b?.let { data.speciesById[it] }
    if ((a != null && sa == null) || (b != null && sb == null) || (sa == null && sb == null)) {
        EmptyState(BittoPose.NoResults, "Pokémon not found", "It isn't in the current game data.", modifier)
        return
    }
    val onSwap = { a = b.also { b = a } }
    if (sa != null && sb != null) CompareContent(data, sa, sb, onSwap = onSwap, onChange = { picking = it }, modifier = modifier)
    else ComparePickContent(data, sa, sb, onPick = { id -> if (sa == null) a = id else b = id }, onSwap = onSwap, onChange = { picking = it }, modifier = modifier)
    picking?.let { side ->
        val other = if (side == CompareSide.A) b else a
        val roster = remember(data, other) { compareRoster(data, exclude = other) }
        SpeciesPickerSheet(roster, { id -> if (side == CompareSide.A) a = id else b = id; picking = null }, { picking = null })
    }
}

/** Item 23: what the empty side's header says, and its search field's heading. */
internal const val COMPARE_PICK_HINT = "Choose below"
internal const val COMPARE_WITH = "Compare with"

/**
 * Item 23: one side set, the other empty: the header (the empty side a quiet tile and [COMPARE_PICK_HINT]), then the Pokémon
 * picker's search and rows (the same field, roster and rows as [SpeciesPickerSheet]) right on the screen. A pick fills the empty
 * side and the screen turns into [CompareContent].
 */
@Composable
internal fun ComparePickContent(
    data: GameData, a: Species?, b: Species?, onPick: (String) -> Unit, onSwap: () -> Unit, onChange: (CompareSide) -> Unit, modifier: Modifier = Modifier,
) {
    val set = a ?: b ?: return
    var query by rememberSaveable { mutableStateOf("") }
    val roster = remember(data, set.id) { compareRoster(data, exclude = set.id) }
    val shown = remember(roster, query) { filterRoster(roster, query) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(modifier.fillMaxSize().hideKeyboardOnDrag(), contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.xl)) {
        item(key = "header") {
            Box(Modifier.padding(horizontal = screenPadding())) { Header(a, a?.let(::displayName).orEmpty(), b, b?.let(::displayName).orEmpty(), onSwap, onChange) }
        }
        item(key = "search") {
            Column(Modifier.padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
                SectionLabel(COMPARE_WITH)
                PixelSearchBar(query, { query = it }, "Search ${roster.size} Pokémon", onClear = { query = "" })
            }
        }
        items(shown, key = { it.id }) { s ->
            // The picker's row: 32dp sprite, type symbols after the name, 48dp min.
            PokemonListRow(
                s.num, displayName(s), s.types, s.spriteId, Modifier.padding(horizontal = screenPadding()), onClick = { onPick(s.id) },
                note = if (s.isUpcoming) ({ NotInChampionsNote() }) else null,
            )
        }
        if (shown.isEmpty()) item(key = "none") {
            Text("No Pokémon to choose here.", Modifier.padding(horizontal = screenPadding(), vertical = Spacing.md), style = MaterialTheme.pokiType.body, color = muted)
        }
    }
}

/** A is always the left column and B the right, in every section; the header ties each sprite to its name. */
@Composable
fun CompareContent(data: GameData, a: Species, b: Species, onSwap: () -> Unit, onChange: (CompareSide) -> Unit, modifier: Modifier = Modifier) {
    val aName = displayName(a)
    val bName = displayName(b)
    val wide = LocalWidthClass.current != WidthClass.Compact
    val speed = remember(a, b) { speedCompare(a, b) }
    val table = remember(data, a, b) { matchupTable(data, a, b) }
    val stats: @Composable () -> Unit = { StatsCard(a, aName, b, bName) }
    val speedCard: @Composable () -> Unit = { SpeedCard(speed, a, aName, b, bName) }
    val damage: @Composable () -> Unit = { DamageCard(table, a, aName, b, bName) }
    val abilities: @Composable () -> Unit = {
        SectionCard("Abilities") {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Abilities(data, a, aName, Modifier.weight(1f))
                Abilities(data, b, bName, Modifier.weight(1f))
            }
        }
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.sm, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        Header(a, aName, b, bName, onSwap, onChange)
        if (wide) {
            // Tablet: numbers on the left, the matrix beside them, abilities (long text) across the bottom.
            Row(horizontalArrangement = Arrangement.spacedBy(Rhythm.block)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) { stats(); speedCard() }
                Column(Modifier.weight(1f)) { damage() }
            }
            abilities()
        } else {
            stats(); speedCard(); damage(); abilities()
        }
    }
}

// ---- Header ----

/** Two columns (A, swap, B). When a word of either name can't fit its column, the sides stack instead. Item 23: a null side is empty. */
@Composable
private fun Header(a: Species?, aName: String, b: Species?, bName: String, onSwap: () -> Unit, onChange: (CompareSide) -> Unit) {
    val style = nameStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val longestWord = remember(aName, bName, style, measurer) {
        listOf(aName.ifEmpty { COMPARE_PICK_HINT }, bName.ifEmpty { COMPARE_PICK_HINT }).flatMap { it.split(NAME_PIECES) }.maxOf { measurer.measure(it, style, maxLines = 1).size.width }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val column = (maxWidth - Dense.rowMin - Spacing.sm * 2) / 2
        if (with(density) { longestWord.toDp() } <= column) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SideOrEmpty(a, aName, end = false, { onChange(CompareSide.A) }, Modifier.weight(1f))
                PixelIconButton(PixelIcons.compare, "Swap sides", onSwap)
                SideOrEmpty(b, bName, end = true, { onChange(CompareSide.B) }, Modifier.weight(1f))
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SideOrEmpty(a, aName, end = false, { onChange(CompareSide.A) }, Modifier.fillMaxWidth())
                PixelIconButton(PixelIcons.swap, "Swap sides", onSwap)
                SideOrEmpty(b, bName, end = false, { onChange(CompareSide.B) }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** Where a name may wrap: after a hyphen or at a space (as [breakAfterHyphen] allows). */
private val NAME_PIECES = Regex("(?<=-)|\\s+")

@Composable
private fun nameStyle(): TextStyle = MaterialTheme.pokiType.bodyLarge.copy(fontWeight = FontWeight.SemiBold)

@Composable
private fun SideOrEmpty(s: Species?, name: String, end: Boolean, onChange: () -> Unit, modifier: Modifier) =
    if (s != null) Side(s, name, end, onChange, modifier) else EmptySide(end, modifier)

/** Item 23: the side still to pick: a quiet sprite tile and [COMPARE_PICK_HINT], mirrored like [Side]; the search sits below. */
@Composable
private fun EmptySide(end: Boolean, modifier: Modifier) {
    val align = if (end) Alignment.End else Alignment.Start
    Column(
        modifier.clearAndSetSemantics { contentDescription = "Empty side. Choose a Pokémon below." },
        horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SpriteSlot(null, "Normal", Sprites.row, contentDescription = null, peekable = false)
        OneLineText(COMPARE_PICK_HINT, style = nameStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = if (end) TextAlign.End else TextAlign.Start)
    }
}

/** Sprite and Change, then the name with its type symbols; B's side is mirrored to the right edge. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Side(s: Species, name: String, end: Boolean, onChange: () -> Unit, modifier: Modifier) {
    val align = if (end) Alignment.End else Alignment.Start
    Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm, align), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (!end) SpriteSlot(s.spriteId, s.types.first(), Sprites.row, contentDescription = null)
            PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, spokenText = "Change $name")
            if (end) SpriteSlot(s.spriteId, s.types.first(), Sprites.row, contentDescription = null)
        }
        // The name and its type symbols share one line, as in the list below (was two lines of full chips; owner rule, 2026-12-26).
        TypeChipFlow(gap = Spacing.xs, lineGap = Spacing.xs, align = align) {
            Text(
                breakAfterHyphen(name), Modifier.semantics { heading() }.realName(name), style = nameStyle(),
                textAlign = if (end) TextAlign.End else TextAlign.Start,
            )
            s.types.forEach { TypeChip(it, size = ChipSize.Symbol) }
        }
    }
}

// ---- Shared table pieces ----

/** The marker beside the higher number, so the win is never colour only. */
private val MARK = 12.dp
private val ROW = 28.dp
/** Rows that carry a side-tag sprite: the 32dp sprite with 2dp air above and below. */
private val SPEED_ROW = Sprites.inline + 4.dp

@Composable
private fun Mark(on: Boolean) =
    if (on) PixelIcon(PixelIcons.arrowUp, null, size = MARK, tint = MaterialTheme.colorScheme.primary) else Spacer(Modifier.width(MARK))

@Composable
private fun Num(value: Int, width: Dp, higher: Boolean, align: TextAlign) = Text(
    "$value", Modifier.width(width), style = MaterialTheme.pokiType.numberDense, textAlign = align, maxLines = 1,
    color = if (higher) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    fontWeight = if (higher) FontWeight.SemiBold else FontWeight.Normal,
)

/** Width of [texts]' widest one-line run in [style]. */
@Composable
private fun widest(texts: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, measurer, density) {
        with(density) { texts.maxOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
    }
}

@Composable
private fun Note(text: String) =
    Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

// ---- Base stats: a mirrored (butterfly) table ----

@Composable
private fun StatsCard(a: Species, aName: String, b: Species, bName: String) {
    val diffs = remember(a, b) { statDiffs(a, b) }
    val numW = widest(listOf("000"), MaterialTheme.pokiType.numberDense) + 1.dp
    val labelW = widest(diffs.map { it.stat?.short ?: "Total" }, MaterialTheme.pokiType.label) + Spacing.sm * 2
    SectionCard("Base stats") {
        Column {
            diffs.forEach { d ->
                if (d.stat == null) PixelDivider(Modifier.padding(vertical = Spacing.xs))
                val verdict = when (d.winner) {
                    CompareSide.A -> "$aName +${d.diff}"
                    CompareSide.B -> "$bName +${-d.diff}"
                    null -> "Equal"
                }
                val max = if (d.stat == null) maxOf(780, d.a, d.b) else 255
                Row(
                    Modifier.fillMaxWidth().heightIn(min = ROW)
                        .clearAndSetSemantics { contentDescription = "${d.stat?.let(::statName) ?: "Total"}: $aName ${d.a}, $bName ${d.b}. $verdict." },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Mark(d.winner == CompareSide.A)
                    Num(d.a, numW, d.winner == CompareSide.A, TextAlign.End)
                    Spacer(Modifier.width(Spacing.sm))
                    StatBar(d.a, d.a, Modifier.weight(1f).graphicsLayer { scaleX = -1f }, max = max) // grows left
                    Text(
                        d.stat?.short ?: "Total", Modifier.width(labelW), style = MaterialTheme.pokiType.label, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    )
                    StatBar(d.b, d.b, Modifier.weight(1f), max = max)
                    Spacer(Modifier.width(Spacing.sm))
                    Num(d.b, numW, d.winner == CompareSide.B, TextAlign.Start)
                    Mark(d.winner == CompareSide.B)
                }
            }
        }
    }
}

// ---- Speed: one row per Pokémon ----

@Composable
private fun SpeedCard(speed: SpeedCompare, a: Species, aName: String, b: Species, bName: String) {
    val labelStyle = MaterialTheme.pokiType.label
    val numW = widest(listOf("000"), MaterialTheme.pokiType.numberDense) + 1.dp
    SectionCard("Speed, Lv 50") {
        Text(speedSummaryText(speed.summary, aName, bName), style = MaterialTheme.pokiType.body)
        val spoken = speed.lines.joinToString(" ") { "${speedLabel(it.label)}: $aName ${it.a}, $bName ${it.b}, ${speedLineVerdict(it, aName, bName)}." }
        // Gap between the two rows so the sprites don't touch.
        Column(Modifier.clearAndSetSemantics { contentDescription = spoken }, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(SIDE_TAG))
                speed.lines.forEach {
                    Text(it.label, Modifier.weight(1f), style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
                }
            }
            listOf(a to Order.FIRST, b to Order.LAST).forEachIndexed { i, (s, wins) ->
                Row(Modifier.fillMaxWidth().heightIn(min = SPEED_ROW), verticalAlignment = Alignment.CenterVertically) {
                    SideTag(s)
                    speed.lines.forEach { l ->
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            Mark(l.order == wins)
                            Num(if (i == 0) l.a else l.b, numW, l.order == wins, TextAlign.End)
                        }
                    }
                }
            }
        }
        Note("Neutral nature at 0 and 32 SP; Max adds +Spe. No items, boosts or Trick Room.")
    }
}

private fun speedLabel(label: String) = if (label == "Max") "Max (32 SP, +Speed nature)" else "$label, neutral nature"

/** A 32dp sprite that stands for a side in a table row or column head; the header names it. */
private val SIDE_TAG = 32.dp

@Composable
private fun SideTag(s: Species) = Box(Modifier.width(SIDE_TAG)) { SpriteSlot(s.spriteId, s.types.first(), Sprites.inline, contentDescription = null) }

// ---- Abilities ----

@Composable
private fun Abilities(data: GameData, s: Species, name: String, modifier: Modifier) {
    var open by rememberSaveable(s.id) { mutableStateOf<String?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SpriteSlot(s.spriteId, s.types.first(), Sprites.inline, Modifier.padding(bottom = Spacing.xs).semantics { heading() }, contentDescription = name)
        abilityRows(data, s).forEach { r ->
            // Two lines of description keep the section short; tapping opens the Dex ability sheet with the full text.
            Column(
                Modifier.fillMaxWidth().heightIn(min = Dense.rowMin)
                    .pixelClickable(onClickLabel = "Show full text") { open = r.id }.semantics(mergeDescendants = true) {},
            ) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(r.name) }
                    },
                    style = MaterialTheme.pokiType.body,
                )
                if (r.desc.isNotEmpty()) Text(
                    r.desc, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    open?.let { id -> AbilitySheet(id, data, s) { open = null } }
}

// ---- Damage taken: a compact matrix ----

private data class Tone(val fill: Color, val ink: Color, val icon: ImageVector)

@Composable
private fun tone(m: Double): Tone {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    // Same ramp as the Pokémon page's matchup groups: stronger fill for ×4 and ×¼. Wave 3 item 7: the one status vocabulary,
    // ▲ for weak and ✓ for resists and immune, drawn in the cell's ink (no gold ⚠, no shields).
    val weak = statusIcon(StatusTone.BAD)
    val fine = statusIcon(StatusTone.GOOD)
    return when {
        m >= 4.0 -> Tone(c.error, c.onError, weak)
        m > 1.0 -> Tone(c.errorContainer, c.onErrorContainer, weak)
        m == 0.0 -> Tone(c.inverseSurface, c.inverseOnSurface, fine)
        m < 0.5 -> Tone(x.success, x.onSuccess, fine)
        else -> Tone(x.successContainer, x.onSuccessContainer, fine)
    }
}

@Composable
private fun DamageCard(table: MatchupTable, a: Species, aName: String, b: Species, bName: String) {
    val footnote = abilityFootnote(table, aName, bName)
    SectionCard("Damage taken") {
        Note(matchupSummaryText(matchupSummary(table), aName, bName))
        Legend(footnote != null)
        Matrix(table, a, aName, b, bName)
        if (table.neutral > 0) Note("Both take normal damage (×1) from the other ${table.neutral} types.")
        footnote?.let { Note(it) }
    }
}

/** The words for the cells' icons: the status is never icon or colour only. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(ability: Boolean) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(2.0 to "Weak", 0.5 to "Resists", 0.0 to "Immune").forEach { (m, word) ->
            val t = tone(m)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Box(Modifier.size(20.dp).background(t.fill, PixelShapes.c2), contentAlignment = Alignment.Center) { PixelImage(t.icon, 16.dp, null, tint = t.ink) }
                Text(word, style = MaterialTheme.pokiType.body)
            }
        }
        if (ability) Text("* Ability", style = MaterialTheme.pokiType.body)
    }
}

@Composable
private fun Matrix(table: MatchupTable, a: Species, aName: String, b: Species, bName: String) {
    val symbols = isRoomyWindow()
    // Chip width: the widest type name in the table plus the small chip's padding and border, and the symbols where there is room.
    val chipW = widest(table.rows.map { it.type.uppercase() }.ifEmpty { listOf("") }, MaterialTheme.pokiType.pixelTag) + 16.dp + if (symbols) chipSymbolWidth(ChipSize.Full) else 0.dp
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // Breathing room so the sprites don't sit on the first row's cells.
        Row(Modifier.padding(bottom = Spacing.sm).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Spacer(Modifier.width(chipW))
            listOf(a, b).forEach { s ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { SpriteSlot(s.spriteId, s.types.first(), Sprites.inline, contentDescription = null) }
            }
        }
        table.rows.forEach { r ->
            Row(
                Modifier.clearAndSetSemantics {
                    contentDescription = matchupSpoken(aName, r.type, r.a, r.aAbility) + ". " + matchupSpoken(bName, r.type, r.b, r.bAbility) + "."
                },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.widthIn(min = chipW)) { TypeChip(r.type, size = ChipSize.Full, symbol = symbols) }
                Cell(r.a, r.aAbility != null, Modifier.weight(1f))
                Cell(r.b, r.bAbility != null, Modifier.weight(1f))
            }
        }
    }
}

/** A tinted box with the icon and "×4"; normal damage is a faint dash. "*" marks a counted ability. */
@Composable
private fun Cell(m: Double, ability: Boolean, modifier: Modifier) {
    val text = matchupWord(m).first + if (ability) "*" else ""
    if (m == 1.0) {
        Box(modifier.heightIn(min = ROW), contentAlignment = Alignment.Center) {
            if (ability) PixelNumber(text, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.pokiType.numberDense)
            else Text("—", style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val t = tone(m)
    Row(
        modifier.heightIn(min = ROW).background(t.fill, PixelShapes.c2).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelImage(t.icon, 16.dp, null, tint = t.ink) // tinted always: the status glyphs keep the cell's ink
        PixelNumber(text, t.ink, style = MaterialTheme.pokiType.numberDense)
    }
}

/** The Damage taken card alone, for its screenshot (the full screen puts it below the first page). */
@Composable
internal fun DamageTakenPreview(data: GameData, a: Species, b: Species) = Column(Modifier.padding(16.dp)) {
    DamageCard(matchupTable(data, a, b), a, displayName(a), b, displayName(b))
}

@Composable
private fun PreviewCompare(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val d = previewDetailData
        CompareContent(d, d.speciesById.getValue("garchomp"), d.speciesById.getValue("zeraoramega"), {}, {})
    }
}

@Preview(showBackground = true, heightDp = 1800) @Composable private fun CompareLight() = PreviewCompare(false)
@Preview(showBackground = true, heightDp = 1800, backgroundColor = 0xFF1B1B1F) @Composable private fun CompareDark() = PreviewCompare(true)
@Preview(showBackground = true, heightDp = 2400, widthDp = 320, fontScale = 1.3f) @Composable private fun CompareNarrowLargeText() = PreviewCompare(false)
