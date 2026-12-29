package app.pokihelp.feature.dex

import app.pokihelp.core.domain.inDex
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.CompareSizes
import app.pokihelp.core.designsystem.components.EmptySlot
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TwoSidedBar
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.filterRoster

/**
 * Compare [aId] with [bId]. Swap and Change act in place, so Back always returns to the screen that opened it. [bId] null (Compare from the
 * peek card) leaves the right side empty, with the Pokémon list right under the two slots; a tap there fills it. Change empties a side again.
 */
@Composable
fun CompareScreen(data: GameData, aId: String, bId: String?, modifier: Modifier = Modifier, onOpenPokemon: (String) -> Unit = {}) {
    var a by rememberSaveable { mutableStateOf<String?>(aId) }
    var b by rememberSaveable { mutableStateOf(bId) }
    val sa = a?.let { data.speciesById[it] }
    val sb = b?.let { data.speciesById[it] }
    if ((a != null && sa == null) || (b != null && sb == null)) {
        EmptyState(BittoPose.NoResults, "Pokémon not found", "It isn't in the current game data.", modifier)
        return
    }
    val onSwap = { a = b.also { b = a } }
    val onChange: (CompareSide) -> Unit = { if (it == CompareSide.A) a = null else b = null }
    if (sa != null && sb != null) CompareContent(data, sa, sb, onSwap, onChange, onOpenPokemon, modifier)
    else Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { // one list: it keeps the reading width in a wide window
        ComparePickContent(data, sa, sb, { id -> if (sa == null) a = id else b = id }, onSwap, onChange, onOpenPokemon, Modifier.widthIn(max = MaxContentWidth))
    }
}

/** What the empty side says, and the heading of the list that fills it. */
internal const val COMPARE_PICK_HINT = "Choose below"
internal const val COMPARE_WITH = "Compare with"

/** The two slots with one (or neither) of them set, then every Pokémon and form to choose from: a tap fills the empty slot, the left one first. */
@Composable
internal fun ComparePickContent(
    data: GameData, a: Species?, b: Species?, onPick: (String) -> Unit, onSwap: () -> Unit, onChange: (CompareSide) -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val set = a ?: b
    var query by rememberSaveable { mutableStateOf("") }
    val roster = remember(data, set?.id) { compareRoster(data, exclude = set?.id) }
    val listed = remember(data) { data.species.count { it.inDex } } // the Dex's own number
    val shown = remember(roster, query) { filterRoster(roster, query) }
    LazyColumn(modifier.fillMaxSize().imePadding().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.md)) {
        item(key = "header") { Slots(a, b, onSwap, onOpen, Modifier.padding(bottom = Spacing.sm), onChange) }
        item(key = "search") {
            SectionLabel(COMPARE_WITH)
            PixelSearchBar(query, { query = it }, dexSearchHint(DexTab.POKEMON, listed), onClear = { query = "" })
            Spacer(Modifier.height(Spacing.xs))
        }
        items(shown, key = { it.id }) { s ->
            DexRow(displayName(s), s.types, s.spriteId, number = s.num, tag = if (s.isUpcoming) "Upcoming" else null, onClick = { onPick(s.id) }, divider = s !== shown.last())
        }
        if (shown.isEmpty()) item(key = "none") { Quiet("No Pokémon to choose here.", Modifier.padding(vertical = Spacing.md)) }
    }
}

/**
 * The two side by side: A is always at the left and B at the right. What both are weak to, the base stats as bars from the middle, Speed at
 * level 50 and the types that hit them differently. [CompareMore] holds the rest, closed at first. In a wide window the damage has its own pane.
 */
@Composable
fun CompareContent(
    data: GameData, a: Species, b: Species, onSwap: () -> Unit, onChange: (CompareSide) -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val table = remember(data, a, b) { matchupTable(data, a, b) }
    val numbers: @Composable () -> Unit = {
        Column {
            Slots(a, b, onSwap, onOpen, Modifier.padding(bottom = Spacing.sm))
            SharedWeakness(matchupSummary(table))
        }
        BaseStats(a, b)
        SpeedAt50(a, b)
    }
    val damage: @Composable () -> Unit = {
        DamageTaken(table, displayName(a), displayName(b))
        CompareMore(data, a, b, onChange)
    }
    @Composable
    fun Pane(modifier: Modifier, bottom: Dp, content: @Composable () -> Unit) =
        Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = bottom), verticalArrangement = Arrangement.spacedBy(CompareSizes.section)) { content() }
    if (LocalWidthClass.current != WidthClass.Compact) {
        // The gap between the panes is as wide as the screen's own edge.
        Row(modifier.fillMaxSize().padding(horizontal = Spacing.xl).padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            Pane(Modifier.weight(1f).fillMaxHeight(), Spacing.xl, numbers)
            Box(Modifier.padding(bottom = Spacing.xl).width(PixelLines.outline).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
            Pane(Modifier.weight(1f).fillMaxHeight(), Spacing.xl, damage)
        }
    } else Pane(modifier.fillMaxSize().padding(horizontal = screenPadding()), Spacing.lg) { numbers(); damage() }
}

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

// ---- The two slots ----

/** The two Pokémon with the swap button between them; [onChange] adds a "Change" under each one that is set. A tap on one opens its page. */
@Composable
private fun Slots(a: Species?, b: Species?, onSwap: () -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier, onChange: ((CompareSide) -> Unit)? = null) =
    Row(modifier.fillMaxWidth().padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Slot(a, onOpen, Modifier.weight(1f), onChange?.let { { it(CompareSide.A) } })
        Column(Modifier.padding(top = Spacing.xs), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            PixelIconButton(PixelIcons.compare, SWAP_SIDES, onSwap, iconSize = Dense.glyph)
            Text(SWAP_SIDES, Modifier.clearAndSetSemantics {}, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Slot(b, onOpen, Modifier.weight(1f), onChange?.let { { it(CompareSide.B) } })
    }

private const val SWAP_SIDES = "Swap sides"

@Composable
private fun Slot(s: Species?, onOpen: (String) -> Unit, modifier: Modifier, onChange: (() -> Unit)?) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.pokiType.cardTitle
    if (s == null) return Column(
        modifier.clearAndSetSemantics { contentDescription = "Empty side. Choose a Pokémon below." }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        EmptySlot(Sprites.hero, plus = false)
        Text(COMPARE_PICK_HINT, style = style, color = soft, textAlign = TextAlign.Center)
    }
    val name = displayName(s)
    // No gap before "Change": its touch target already keeps 4 dp above the drawn button.
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open its page") { onOpen(s.id) }.semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            SpriteSlot(s.spriteId, s.types.first(), Sprites.hero, contentDescription = null)
            Text(breakAfterHyphen(name), Modifier.realName(name), style = style, textAlign = TextAlign.Center)
            Row(Modifier.heightIn(min = Dense.glyph), horizontalArrangement = Arrangement.spacedBy(CompareSizes.gap), verticalAlignment = Alignment.CenterVertically) { s.types.forEach { TypeIcon(it) } }
        }
        if (onChange != null) PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Change $name")
    }
}

/** "▲ Both weak to Ice", or a check when they share no weakness. */
@Composable
private fun SharedWeakness(s: MatchupSummary) = Row(Modifier.heightIn(min = CompareSizes.tallLine), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    val tone = if (s.shared.isEmpty()) StatusTone.GOOD else StatusTone.BAD
    PixelGlyph(statusGlyph(tone) ?: Glyphs.problem, height = Spacing.md, tint = statusInk(tone))
    Text(sharedWeaknessText(s), style = MaterialTheme.pokiType.label)
}

// ---- Base stats and Speed ----

/** Widths that hold numbers grow with the text, so the bars stay centred. */
@Composable
private fun textDp(w: Int): Dp = w.dp * maxOf(1f, LocalDensity.current.fontScale)

@Composable
private fun BaseStats(a: Species, b: Species) = Column {
    SectionLabel("Base stats")
    val diffs = remember(a, b) { statDiffs(a, b) }
    diffs.forEach { d ->
        val stat = d.stat
        if (stat == null) {
            PixelDivider(Modifier.padding(top = Spacing.xs))
            NumbersRow("Total", d.a, d.b, statSpoken(d, displayName(a), displayName(b)))
        } else Row(
            Modifier.fillMaxWidth().heightIn(min = CompareSizes.line).clearAndSetSemantics { contentDescription = statSpoken(d, displayName(a), displayName(b)) },
            horizontalArrangement = Arrangement.spacedBy(CompareSizes.gap), verticalAlignment = Alignment.CenterVertically,
        ) {
            StatNumber(d.a, d.diff, Modifier.width(textDp(60)), left = true)
            TwoSidedBar(d.a, d.winner == CompareSide.A, toLeft = true, Modifier.weight(1f))
            Text(stat.short, Modifier.width(textDp(32)), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
            TwoSidedBar(d.b, d.winner == CompareSide.B, toLeft = false, Modifier.weight(1f))
            StatNumber(d.b, -d.diff, Modifier.width(textDp(60)), left = false)
        }
    }
}

private fun statSpoken(d: StatDiff, aName: String, bName: String): String {
    val verdict = when (d.winner) { CompareSide.A -> "$aName +${d.diff}"; CompareSide.B -> "$bName +${-d.diff}"; null -> "Equal" }
    return "${d.stat?.let(::statName) ?: "Total"}: $aName ${d.a}, $bName ${d.b}. $verdict."
}

/** A side's number against the outer edge of its bar, with the [gain] over the other side when it is the higher one. */
@Composable
private fun StatNumber(value: Int, gain: Int, modifier: Modifier, left: Boolean) = Row(
    modifier, Arrangement.spacedBy(Spacing.xs, if (left) Alignment.End else Alignment.Start), Alignment.CenterVertically,
) {
    val mark: @Composable () -> Unit = { if (gain > 0) Text("+$gain", style = MaterialTheme.pokiType.caption, color = MaterialTheme.pokiColors.success, maxLines = 1, softWrap = false) }
    if (left) mark()
    Text(
        "$value", style = MaterialTheme.pokiType.numberDense, fontWeight = if (gain > 0) FontWeight.SemiBold else null,
        color = if (gain > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
    )
    if (!left) mark()
}

/** Two large numbers with what they are between them; the higher one in the ink. */
@Composable
private fun NumbersRow(label: String, a: Int, b: Int, spoken: String) = Row(
    Modifier.fillMaxWidth().heightIn(min = CompareSizes.tallLine).clearAndSetSemantics { contentDescription = spoken }, verticalAlignment = Alignment.CenterVertically,
) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    @Composable
    fun Big(n: Int, higher: Boolean) = Text(
        "$n", Modifier.weight(1f), style = MaterialTheme.pokiType.numberMid, fontWeight = if (higher) null else FontWeight.Medium,
        color = if (higher) MaterialTheme.colorScheme.onSurface else soft, textAlign = TextAlign.Center, maxLines = 1,
    )
    Big(a, a > b)
    Text(label, Modifier.width(textDp(64)), style = MaterialTheme.pokiType.caption, color = soft, textAlign = TextAlign.Center, maxLines = 1)
    Big(b, b > a)
}

@Composable
private fun SpeedAt50(a: Species, b: Species) = Column {
    SectionLabel("Speed, Lv 50")
    val aName = displayName(a)
    val bName = displayName(b)
    remember(a, b) { speedCompare(a, b) }.lines.forEach { NumbersRow(it.label, it.a, it.b, "${speedLabel(it.label)}: $aName ${it.a}, $bName ${it.b}, ${speedLineVerdict(it, aName, bName)}.") }
}

private fun speedLabel(label: String) = if (label == "Max") "Max (32 SP, +Speed nature)" else "$label, neutral nature"

// ---- Damage taken ----

/** The types that hit the two differently, worst first, then the rest in words. "*" marks an ability that is counted, told under the list. */
@Composable
private fun DamageTaken(table: MatchupTable, aName: String, bName: String) = BoxWithConstraints {
    val large = isLargeText()
    val measurer = rememberTextMeasurer()
    val badge = MaterialTheme.pokiType.label
    val density = LocalDensity.current
    val rows = remember(table) { differingRows(table) }
    // The type's name goes where the two words would not fit beside it (large text in a narrow window); its symbol says it then.
    val widest = remember(rows, badge, density) {
        with(density) { (rows.flatMap { listOf(it.a to it.aAbility, it.b to it.bAbility) }.maxOfOrNull { (m, ability) -> measurer.measure(damageWord(m, ability != null), badge).size.width } ?: 0).toDp() } + CompareSizes.badgeExtra
    }
    val typeWidth = CompareSizes.typeColumn * if (large) density.fontScale.coerceAtMost(1.3f) else 1f
    val named = (maxWidth - typeWidth - Spacing.sm * 2) / 2 >= widest
    Column {
        SectionLabel("Damage taken")
        rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = CompareSizes.tallLine).clearAndSetSemantics {
                    contentDescription = matchupSpoken(aName, r.type, r.a, r.aAbility) + ". " + matchupSpoken(bName, r.type, r.b, r.bAbility) + "."
                },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(if (named) Modifier.width(typeWidth) else Modifier.widthIn(min = Dense.glyph)) { TypeChip(r.type, size = if (named) ChipSize.Full else ChipSize.Symbol) }
                DamageCell(r.a, r.aAbility != null, Modifier.weight(1f))
                DamageCell(r.b, r.bAbility != null, Modifier.weight(1f))
            }
        }
        Quiet(sameDamageText(table), Modifier.padding(top = Spacing.sm))
        abilityFootnote(table, aName, bName)?.let { Quiet(it, Modifier.padding(top = Spacing.sm)) }
    }
}

/** "×4 Weak", "×0 Immune*"; normal damage is the plain "×1". */
private fun damageWord(m: Double, ability: Boolean): String = matchupWord(m).let { (times, word) -> if (m == 1.0) times else "$times $word" } + if (ability) "*" else ""

@Composable
private fun DamageCell(m: Double, ability: Boolean, modifier: Modifier) {
    val text = damageWord(m, ability)
    if (m == 1.0) Text(text, modifier, style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    else StatusBadge(text, if (m > 1.0) StatusTone.BAD else StatusTone.GOOD, modifier)
}

// ---- Behind the arrow ----

/** Change a side, who is faster in words, and both sides' abilities. */
@Composable
private fun CompareMore(data: GameData, a: Species, b: Species, onChange: (CompareSide) -> Unit) = Column {
    var open by rememberSaveable { mutableStateOf(false) }
    val aName = displayName(a)
    val bName = displayName(b)
    SectionLabel(COMPARE_MORE, open = open, onToggle = { open = !open })
    if (!open) return@Column
    Text(speedSummaryText(remember(a, b) { speedCompare(a, b) }.summary, aName, bName), style = MaterialTheme.pokiType.body)
    Quiet("Speed at 0 and 32 SP is with a neutral nature; Max adds +Spe. No items, boosts or Trick Room.")
    Row(Modifier.padding(top = Rhythm.block), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Abilities(data, a, aName, Modifier.weight(1f)) { onChange(CompareSide.A) }
        Abilities(data, b, bName, Modifier.weight(1f)) { onChange(CompareSide.B) }
    }
}

internal const val COMPARE_MORE = "Abilities and change"

@Composable
private fun Abilities(data: GameData, s: Species, name: String, modifier: Modifier, onChange: () -> Unit) {
    var open by rememberSaveable(s.id) { mutableStateOf<String?>(null) }
    Column(modifier) {
        PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Change $name")
        Text(name, Modifier.padding(top = Spacing.sm).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
        abilityRows(data, s).forEach { r ->
            // Two lines of description keep the section short; a tap opens the ability with the full text.
            Column(Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).pixelClickable(onClickLabel = "Show full text") { open = r.id }.semantics(mergeDescendants = true) {}) {
                Text(r.name, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
                if (r.desc.isNotEmpty()) Text(r.desc, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    open?.let { id -> AbilitySheet(id, data, s) { open = null } }
}

@Composable
private fun PreviewCompare(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val d = previewDetailData
        CompareContent(d, d.speciesById.getValue("garchomp"), d.speciesById.getValue("zeraoramega"), {}, {}, {})
    }
}

@Preview(showBackground = true, heightDp = 1200) @Composable private fun CompareLight() = PreviewCompare(false)
@Preview(showBackground = true, heightDp = 1200, backgroundColor = 0xFF121430) @Composable private fun CompareDark() = PreviewCompare(true)
@Preview(showBackground = true, heightDp = 1600, widthDp = 320, fontScale = 1.3f) @Composable private fun CompareNarrowLargeText() = PreviewCompare(false)
