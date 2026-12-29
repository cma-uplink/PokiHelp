package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.components.PinnedChoice
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.inChampions
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.pro.previewUsageFormat
import app.pokihelp.feature.pro.shortSource
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.feature.teams.PICKER_NATURES
import app.pokihelp.feature.teams.valueInk

/**
 * The nature picker: the search, the current nature pinned with its real effect for this Pokémon, [FOR_THIS_SLOT] (what players run on
 * it, with its share, then what its role wants) as rows, then every nature by the stat it raises in two columns, the group of [first]
 * (the current move's stat) before the others, and "Neutral" last (Serious; the four Champions lacks stand in one line under it).
 * A long press shows what a nature does to this Pokémon under its row ("Spe 154 → 169 · SpA 90 → 81"), and TalkBack reads the same
 * numbers in the cell's one sentence. [effect] gives those numbers: null where the caller has no Pokémon stats, and then the lines say
 * what the nature is for instead. The search reads stat words too ("+spe", "-atk", "speed"). [repeatChosen]: the chosen nature also
 * keeps its place, and its share, under [FOR_THIS_SLOT] (the calc). [onClear]: the cross on it, back to a neutral nature. The line of "Chosen" names the shares' source; the credit sits at the list's end.
 */
@Composable
internal fun SetNatureSheet(
    current: Nature, recommended: List<Nature>, usage: SlotUsage?, effect: ((Nature) -> List<StatDelta>)?, onPick: (Nature) -> Unit, onDismiss: () -> Unit,
    first: Stat? = null, repeatChosen: Boolean = false, onClear: (() -> Unit)? = null,
) = PickerDialog("Choose nature", onDismiss) { SetNatureBody(current, recommended, usage, effect, onPick, first, repeatChosen, onClear) }

/** What a nature's long press is called in TalkBack. */
internal const val SHOW_NATURE_EFFECT = "Show the stat changes"

@Composable
internal fun ColumnScope.SetNatureBody(
    current: Nature, recommended: List<Nature>, usage: SlotUsage?, effect: ((Nature) -> List<StatDelta>)?, onPick: (Nature) -> Unit,
    first: Stat? = null, repeatChosen: Boolean = false, onClear: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    var query by rememberSaveable { mutableStateOf("") }
    var peek by rememberSaveable { mutableStateOf<String?>(null) } // "section:NATURE": the nature a long press opened
    val searching = normalizeForSearch(query).isNotEmpty()
    val sections = remember(query, recommended, first, current, repeatChosen) {
        if (!searching) natureGridSections(recommended, first).map { (h, l) -> (h as String?) to if (h == FOR_THIS_SLOT && !repeatChosen) l - current else l }
        else listOf<Pair<String?, List<Nature>>>(null to searchNatures(PICKER_NATURES, query))
    }.filter { it.second.isNotEmpty() }
    val share = remember(usage) { usage?.natures.orEmpty().associate { it.first to it.second } }
    val effects = remember(effect) { if (effect == null) emptyMap() else PICKER_NATURES.associateWith(effect) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        PixelSearchBar(query, { query = it }, "Search natures")
        ChosenNature(current, effects[current], share[current].takeIf { !repeatChosen }, Modifier.padding(top = 12.dp), onClear.takeIf { current.plus != null }, usage?.takeIf { share.isNotEmpty() }?.let { u -> { ShareCaption(shareLabel(u.live, u.source, atLeast = !u.live)) } })
    }
    val list = rememberLazyListState()
    val scrolled by remember(list) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 } }
    // Once the list moves under what is pinned, a line says so.
    val line = Modifier.drawWithContent { drawContent(); if (scrolled) drawRect(c.outline, size = Size(size.width, 1.dp.toPx())) }
    LazyColumn(Modifier.fillMaxWidth().then(line).hideKeyboardOnDrag(), list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        sections.forEach { (header, natures) ->
            val name = header ?: "found"
            fun press(n: Nature): () -> Unit = { "$name:${n.name}".let { peek = if (peek == it) null else it } }
            if (header != null) item(key = "header:$header") {
                SectionLabel(header, Modifier.padding(top = 12.dp))
            }
            if (header == FOR_THIS_SLOT) itemsIndexed(natures, key = { _, n -> "$name:${n.name}" }) { i, n ->
                NatureRow(n, n == current, share[n], effects[n], { onPick(n) }, press(n))
                if (peek == "$name:${n.name}") NaturePeekLine(n, effects[n])
                if (i < natures.lastIndex) PixelDivider()
            } else items(natures.chunked(2), key = { pair -> "$name:${pair.joinToString { it.name }}" }) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    pair.forEach { n -> NatureCell(n, n == current, share[n].takeIf { header == null }, effects[n], { onPick(n) }, press(n), Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                pair.firstOrNull { "$name:${it.name}" == peek }?.let { n -> NaturePeekLine(n, effects[n]) }
            }
        }
        if (!searching) item(key = "nature:greyed") {
            Text(GREYED_NATURES_LINE, Modifier.padding(top = 4.dp), style = t.caption, color = c.onSurfaceVariant) // a note: it may wrap, never cut a name
        }
        if (sections.isEmpty()) item(key = "nature:empty") {
            Text(noMatchText("nature", false), Modifier.padding(top = 16.dp), style = t.body, color = c.onSurfaceVariant)
        }
        item(key = "nature:footer") { if (usage != null && share.isNotEmpty()) UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 16.dp)) }
    }
}

/** What a nature's row and cell share: the tap, the long press ([onPeek]) and the one sentence TalkBack reads. A nature Champions lacks can't be picked. */
@Composable
private fun Modifier.natureChoice(n: Nature, chosen: Boolean, spoken: String, onPick: () -> Unit, onPeek: () -> Unit): Modifier =
    if (n.inChampions) longPressAction(SHOW_NATURE_EFFECT, onPeek).pixelClickable(role = Role.RadioButton, onClick = onPick).clearAndSetSemantics {
        contentDescription = spoken; selected = chosen; role = Role.RadioButton
        onClick { onPick(); true }
        onLongClick(SHOW_NATURE_EFFECT) { onPeek(); true }
    } else clearAndSetSemantics { contentDescription = spoken; role = Role.RadioButton; disabled() }

/** One nature under [FOR_THIS_SLOT]: name, what it changes, and its [share] at the end. 48dp with the line under it. */
@Composable
internal fun NatureRow(n: Nature, chosen: Boolean, share: Double?, effect: List<StatDelta>?, onPick: () -> Unit, onPeek: () -> Unit) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).natureChoice(n, chosen, natureTileSpoken(n, effect, share, suggested = true), onPick, onPeek),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(n.displayName, Modifier.widthIn(min = 64.dp), style = t.cardTitle, maxLines = 1, softWrap = false)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { NatureChange(n, t.label) }
        share?.let { Text("${sharePercent(it)}%", style = t.numberDense, color = valueInk(onSelection = false), maxLines = 1, softWrap = false) }
    }
}

/** One nature of a group, half the list wide and 48dp high (a neutral one 40): the name over "▲ Spe ▼ SpA". Greyed when Champions lacks it. */
@Composable
internal fun NatureCell(
    n: Nature, chosen: Boolean, share: Double?, effect: List<StatDelta>?, onPick: () -> Unit, onPeek: () -> Unit, modifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.heightIn(min = 48.dp).natureChoice(n, chosen, natureTileSpoken(n, effect, share), onPick, onPeek),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(n.displayName, style = t.cardTitle, color = if (n.inChampions) Color.Unspecified else soft, maxLines = 1, softWrap = false)
        if (!n.inChampions) Text(NOT_IN_CHAMPIONS, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else if (n.plus != null) Row(horizontalArrangement = Arrangement.spacedBy(NATURE_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) { NatureChange(n, t.caption) }
    }
}

/** Under a nature's row after a long press: "Adamant: Atk 182 → 200 · SpA 90 → 81" (or what it is for, without numbers). */
@Composable
private fun NaturePeekLine(n: Nature, effect: List<StatDelta>?) =
    FitText("${n.displayName}: ${natureEffectLine(n, effect)}", MaterialTheme.pokiType.numberDense, Modifier.fillMaxWidth().padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)

/** The slot's nature, pinned over the groups: the name, then its effect for this Pokémon on one line ([natureEffectLine]), and its [share]. */
@Composable
internal fun ChosenNature(current: Nature, effect: List<StatDelta>?, share: Double?, modifier: Modifier = Modifier, onClear: (() -> Unit)? = null, note: (@Composable () -> Unit)? = null) {
    val t = MaterialTheme.pokiType
    PinnedChoice("Chosen: " + natureTileSpoken(current, effect, share), modifier, onClear, clearSpoken = "Remove ${current.displayName}", trailing = share?.let { { ChosenShare(it) } }, note = note) {
        Text(current.displayName, style = t.cardTitle, maxLines = 1, softWrap = false)
        Text(natureEffectLine(current, effect), style = t.caption, maxLines = 2)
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
