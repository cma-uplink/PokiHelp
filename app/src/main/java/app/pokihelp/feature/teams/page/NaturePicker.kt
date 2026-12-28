package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.components.PinnedChoice
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.DEFAULT_NATURE
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.inChampions
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.pro.previewUsageFormat
import app.pokihelp.feature.pro.shortSource
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.feature.teams.PICKER_NATURES
import app.pokihelp.feature.teams.natureSearchHint
import app.pokihelp.feature.teams.valueInk

/**
 * The nature picker (wave 4, pattern 3): the search, the current nature pinned with its real effect for this Pokémon and a × that
 * resets it to Serious (the neutral default; one undo step), then a two-column grid of compact tiles: [FOR_THIS_SLOT] (what players
 * run on it, with its share, then what its role wants), then all 21 by the stat they raise, then "No change" (Serious, and the four
 * Champions lacks, greyed). A tile is the name over "▲Spe ▼SpA"; a long press shows what it does to this Pokémon under its row
 * ("Spe 154 → 169 · SpA 90 → 81"), and TalkBack reads the same numbers in the tile's one sentence. [effect] gives those numbers:
 * null where the caller has no Pokémon stats (the calc and other screens), and then the lines say what the nature is for instead.
 * The search reads stat words too ("+spe", "-atk", "speed"). The share header names its source; the credit sits at the list's end.
 */
@Composable
internal fun SetNatureSheet(
    current: Nature, recommended: List<Nature>, usage: SlotUsage?, effect: ((Nature) -> List<StatDelta>)?, onPick: (Nature) -> Unit, onDismiss: () -> Unit,
) = PickerDialog("Choose nature", onDismiss) { SetNatureBody(current, recommended, usage, effect, onPick) }

/** What the tiles' long press is called in TalkBack. */
internal const val SHOW_NATURE_EFFECT = "Show the stat changes"

@Composable
internal fun ColumnScope.SetNatureBody(
    current: Nature, recommended: List<Nature>, usage: SlotUsage?, effect: ((Nature) -> List<StatDelta>)?, onPick: (Nature) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    var query by rememberSaveable { mutableStateOf("") }
    var peek by rememberSaveable { mutableStateOf<String?>(null) } // "section:NATURE": the tile a long press opened
    val sections = remember(query, recommended) {
        if (normalizeForSearch(query).isEmpty()) natureGridSections(recommended).map { it.first as String? to it.second }
        else listOf<Pair<String?, List<Nature>>>(null to searchNatures(PICKER_NATURES, query))
    }
    val share = remember(usage) { usage?.natures.orEmpty().associate { it.first to it.second } }
    val effects = remember(effect) { if (effect == null) emptyMap() else PICKER_NATURES.associateWith(effect) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelSearchBar(query, { query = it }, natureSearchHint())
        ChosenNature(current, effects[current], share[current], if (current != DEFAULT_NATURE) { { onPick(DEFAULT_NATURE) } } else null, Modifier.padding(bottom = 8.dp))
    }
    LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        item(key = "nature:line") { Box(Modifier.fillMaxWidth().height(1.dp).background(c.outline)) }
        sections.forEach { (header, list) ->
            if (header != null && list.isNotEmpty()) item(key = "header:$header") {
                Column {
                    SectionLabel(header, Modifier.padding(top = 12.dp))
                    if (header == FOR_THIS_SLOT && usage != null && list.any { it in share }) {
                        ShareCaption(shareLabel(usage.live, usage.source, atLeast = !usage.live), Modifier.padding(bottom = 4.dp))
                    }
                }
            }
            items(list.chunked(2), key = { pair -> "${header ?: "found"}:${pair.joinToString { it.name }}" }) { pair ->
                val peeked = pair.firstOrNull { "${header ?: "found"}:${it.name}" == peek }
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { n ->
                            val key = "${header ?: "found"}:${n.name}"
                            NatureTile(
                                n, n == current, share[n].takeIf { header == FOR_THIS_SLOT || header == null }, effects[n], { onPick(n) },
                                { peek = if (peek == key) null else key }, Modifier.weight(1f), suggested = header == FOR_THIS_SLOT,
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                    peeked?.let { n -> NaturePeekLine(n, effects[n]) }
                }
            }
        }
        if (normalizeForSearch(query).isEmpty()) item(key = "nature:greyed") {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.cross, null, size = 16.dp, tint = c.onSurfaceVariant)
                Text(GREYED_NATURES_LINE, Modifier.weight(1f), style = t.caption, color = c.onSurfaceVariant) // a note: it may wrap, never cut a name
            }
        }
        if (sections.all { it.second.isEmpty() }) item(key = "nature:empty") {
            Text(noMatchText("nature", false), Modifier.padding(top = 16.dp), style = t.body, color = c.onSurfaceVariant)
        }
        item(key = "nature:footer") { if (usage != null && share.isNotEmpty()) UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 16.dp)) }
    }
}

/**
 * One compact nature tile, 48 dp tall: the name (and its [share], right) over "▲Spe ▼SpA", "Neutral" or "Not in Champions yet".
 * Selected: the selection ink and its notch. The four Champions lacks are greyed and can't be picked. A long press calls [onPeek].
 * TalkBack reads one sentence ([natureTileSpoken]).
 */
@Composable
internal fun NatureTile(
    n: Nature, selected: Boolean, share: Double?, effect: List<StatDelta>?, onPick: () -> Unit, onPeek: () -> Unit, modifier: Modifier = Modifier,
    suggested: Boolean = false,
) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val available = n.inChampions
    val spoken = natureTileSpoken(n, effect, share, suggested)
    val muted = if (selected) pick.content.copy(alpha = 0.8f) else c.onSurfaceVariant
    PixelSurface(
        modifier.heightIn(min = 48.dp)
            .then(if (available) Modifier.longPressAction(SHOW_NATURE_EFFECT, onPeek) else Modifier)
            .semantics { contentDescription = spoken; this.selected = selected },
        shape = PixelShapes.c4,
        color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) pick.content else c.onSurface,
        shadow = if (selected || !available) 0.dp else 2.dp,
        onClick = onPick, enabled = available, role = Role.RadioButton,
    ) {
        if (selected) SelectedNotch(pick.notch)
        Column(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 8.dp, vertical = 4.dp).clearAndSetSemantics {},
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FitText(n.displayName, t.body, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                share?.takeIf { available }?.let { Text("${sharePercent(it)}%", style = t.numberDense, color = valueInk(onSelection = selected), maxLines = 1, softWrap = false) }
            }
            when {
                !available -> FitText(NOT_IN_CHAMPIONS, t.caption, color = muted)
                n.plus == null -> FitText(NEUTRAL_NATURE, t.body, color = muted)
                else -> Row(horizontalArrangement = Arrangement.spacedBy(NATURE_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
                    NatureChange(n, t.body, if (selected) pick.content else null)
                }
            }
        }
    }
}

/** Under a tile's row after a long press: "Adamant: Atk 182 → 200 · SpA 90 → 81" (or what it is for, without numbers). */
@Composable
private fun NaturePeekLine(n: Nature, effect: List<StatDelta>?) =
    FitText("${n.displayName}: ${natureEffectLine(n, effect)}", MaterialTheme.pokiType.numberDense, Modifier.fillMaxWidth().padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)

/**
 * The slot's nature, pinned over the grid: the [app.pokihelp.core.designsystem.components.CHOSEN_EYEBROW] block with the name and
 * "▲Spe ▼SpA", then its effect for this Pokémon on one line ([natureEffectLine]). Its × ([onClear]) resets to Serious; none
 * when Serious is already chosen.
 */
@Composable
internal fun ChosenNature(current: Nature, effect: List<StatDelta>?, share: Double?, onClear: (() -> Unit)?, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    PinnedChoice(
        "Chosen: " + natureTileSpoken(current, effect, share), modifier, onClear, clearSpoken = "Reset to ${DEFAULT_NATURE.displayName}, no stat change",
    ) { muted ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(NATURE_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
                FitText(current.displayName, t.body, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold)
                NatureChange(current, t.body, MaterialTheme.selection.content)
            }
            share?.let { Text("${sharePercent(it)}%", style = t.numberMid, color = valueInk(onSelection = true), maxLines = 1, softWrap = false) }
        }
        FitText(natureEffectLine(current, effect), t.numberDense, color = muted)
    }
}

/** Gap between the name and each stat, and an arrow's size and its gap to the word: [natureChangeDp] measures with these. */
internal const val NATURE_GAP_DP = 8f
internal const val NATURE_ARROW_DP = 80f / 7
internal const val NATURE_ARROW_GAP_DP = 6f

/** Width, in dp, the stat change takes after the name, from the two stat words' widths: two gaps, two arrows and their gaps. */
internal fun natureChangeDp(plusWordDp: Float, minusWordDp: Float): Float =
    2 * (NATURE_GAP_DP + NATURE_ARROW_DP + NATURE_ARROW_GAP_DP) + plusWordDp + minusWordDp

/**
 * "▲Spe ▼Atk" (no brackets): each arrow 6 dp before its word, the raised stat in the success colour and the
 * lowered one in the error colour ([tint] instead, on a selected row); nothing for a neutral nature. The picker rows and every
 * nature field draw it, so the arrows never sit on the letters. Place it in a Row spaced [NATURE_GAP_DP] after the name.
 */
@Composable
internal fun NatureChange(n: Nature, style: TextStyle, tint: Color? = null) {
    val plus = n.plus ?: return
    val minus = n.minus!!
    ArrowStat(Glyphs.raise, plus.short, tint ?: MaterialTheme.pokiColors.success, style)
    ArrowStat(Glyphs.lower, minus.short, tint ?: MaterialTheme.colorScheme.error, style)
}

@Composable
private fun ArrowStat(arrow: Glyph, word: String, colour: Color, style: TextStyle) =
    Row(horizontalArrangement = Arrangement.spacedBy(NATURE_ARROW_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(arrow, tint = colour, scale = NATURE_ARROW_DP / arrow.width)
        Text(word, style = style, color = colour, maxLines = 1, softWrap = false)
    }

@Composable
internal fun NaturePickerPreview(dark: Boolean) = PickerDialogPreview("Choose nature", dark) {
    run {
        val usage = SlotUsage(
            emptyList(), emptyList(), emptyList(), listOf(Nature.JOLLY to 0.52, Nature.ADAMANT to 0.31), emptyList(), live = false,
            source = shortSource(usageSourceText("Smogon", previewUsageFormat)), pairingGuessed = false,
        )
        // Garchomp with 32 Atk and 32 Spe SP: Jolly reads "Spe 154 → 169 · SpA 100 → 90".
        val base = Stats(108, 130, 95, 80, 85, 102)
        val sp = Stats(2, 32, 0, 0, 0, 32)
        SetNatureBody(Nature.JOLLY, listOf(Nature.JOLLY, Nature.ADAMANT, Nature.CAREFUL), usage, { natureEffect(base, sp, it, 32) }, {})
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f) @Composable private fun NaturePickerSmall() = NaturePickerPreview(false)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun NaturePickerSmallDark() = NaturePickerPreview(true)
