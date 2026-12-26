package app.pokihelp.feature.teams.page

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.teams.natureSpoken
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.core.domain.inChampions
import app.pokihelp.feature.teams.natureSearchHint
import app.pokihelp.feature.teams.PICKER_NATURES
import app.pokihelp.feature.pro.previewUsageFormat
import app.pokihelp.feature.pro.shortSource
import app.pokihelp.feature.pro.usageSourceText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.valueInk
import app.pokihelp.feature.teams.natureHint

/**
 * The team editor's nature picker (spec 30, B29): [FOR_THIS_SLOT] first (the current nature, then the first three [recommended]:
 * what players use, then what its role wants), then the rest by the stat they raise. Each row is two lines: the name with its
 * raised and lowered stats (and its share of the Pokémon's sets, right), then the one level-50 change that matters for this
 * set ([keyDelta]; [unused] is the attacking stat it never uses). Its arrow opens the whole change and when to pick it. The
 * search reads stat words too ("+spe", "-atk", "speed"). The share header names its source; the credit sits at the list's end.
 */
@Composable
internal fun SetNatureSheet(
    current: Nature, recommended: List<Nature>, usage: SlotUsage?, deltas: (Nature) -> List<StatDelta>, onPick: (Nature) -> Unit, onDismiss: () -> Unit,
    unused: Stat? = null,
) = PixelBottomSheet(onDismiss, title = "Choose nature") { SetNatureBody(current, recommended, usage, deltas, onPick, unused) }

@Composable
private fun ColumnScope.SetNatureBody(current: Nature, recommended: List<Nature>, usage: SlotUsage?, deltas: (Nature) -> List<StatDelta>, onPick: (Nature) -> Unit, unused: Stat?) {
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(emptyList<Nature>()) }
    val sections = remember(query, recommended, current) {
        if (query.isBlank()) natureSections(current, recommended).map { it.first as String? to it.second }
        else listOf<Pair<String?, List<Nature>>>(null to searchNatures(PICKER_NATURES, query))
    }
    val share = remember(usage) { usage?.natures.orEmpty().associate { it.first to it.second } }
    // Every row's stat line at one size: the size the longest line (of the whole list, searched or not) needs in a row.
    val t0 = MaterialTheme.pokiType
    val lines = remember(current) { PICKER_NATURES.filter { it != current && it.inChampions }.map { deltas(it).joinToString(" · ", transform = ::deltaText) }.filter { it.isNotEmpty() } }
    var lineWidth by remember { mutableIntStateOf(0) } // the narrowest row's room for the line, in px
    val measurer = rememberTextMeasurer()
    val lineSize = remember(lines, lineWidth, t0.numberDense, measurer) {
        if (lineWidth <= 0) t0.numberDense.fontSize
        else commonLineSize(lines, t0.numberDense.fontSize.value, t0.caption.fontSize.value) { text, sp -> measurer.measure(text, t0.numberDense.copy(fontSize = sp.sp), maxLines = 1, softWrap = false).size.width <= lineWidth }.sp
    }
    PickerSheetBody(
        PickerControls(query, { query = it }, natureSearchHint()), sections, { it.name }, noMatchText("nature", false),
        note = { header -> if (header == FOR_THIS_SLOT && usage != null && sections.firstOrNull()?.second.orEmpty().any { it in share }) ShareCaption(shareLabel(usage.live, usage.source, atLeast = !usage.live), Modifier.padding(bottom = 4.dp)) },
        footer = { if (usage != null && share.isNotEmpty()) UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 16.dp)) },
    ) { n ->
        val t = MaterialTheme.pokiType
        val selected = n == current
        val available = n.inChampions // the four Champions lacks: greyed, the items' "Not in Champions yet" mark, can't be picked
        val expanded = n in open
        PickRow(
            selected, { onPick(n) }, enabled = available,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    share[n]?.let { s -> Text("${Math.round(s * 100)}%", style = t.numberMid, color = valueInk(onSelection = selected), maxLines = 1, softWrap = false) }
                    if (available && n.plus != null) PixelIconButton(
                        if (expanded) PixelIcons.chevronUp else PixelIcons.chevronDown, if (expanded) "Hide ${n.displayName}'s details" else "${n.displayName}: all changes",
                        { open = if (expanded) open - n else open + n }, Modifier.expandState(expanded), boxed = false,
                    )
                }
            },
        ) { muted ->
            // Line 1: "Timid ▲Spe ▼Atk", one line in the body face.
            NatureNameLine(n, if (available) null else muted, if (selected) muted else null)
            if (!available) NotInChampionsNote(muted)
            else if (n != current) {
                val all = deltas(n)
                // Line 2: the one change that matters here; open, the whole line (one size in every row) and when to pick it.
                if (!expanded) keyDelta(all, n, unused)?.let { d -> Text(deltaText(d), style = t.numberDense, color = muted, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                else {
                    if (all.isNotEmpty()) Text(
                        all.joinToString(" · ", transform = ::deltaText), Modifier.fillMaxWidth().onSizeChanged { if (lineWidth == 0 || it.width < lineWidth) lineWidth = it.width },
                        style = t.numberDense.copy(fontSize = lineSize), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                    Text(natureHint(n), style = t.body, color = muted)
                }
            } else Text(if (expanded) natureHint(n) else CURRENT_NATURE, style = t.body, color = muted, maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The current nature's second line: nothing changes if it stays. */
internal const val CURRENT_NATURE = "Current nature"

/** "Timid ▲Spe ▼Atk": the name, then the raised stat in the success colour and the lowered one in the error colour (both [tint] on a selected row). */
@Composable
private fun NatureNameLine(n: Nature, nameTint: Color?, tint: Color?) {
    val t = MaterialTheme.pokiType
    val spoken = natureSpoken(n)
    Row(Modifier.clearAndSetSemantics { contentDescription = spoken }, horizontalArrangement = Arrangement.spacedBy(NATURE_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(n.displayName, Modifier.weight(1f, fill = false), style = t.body, fontWeight = FontWeight.SemiBold, color = nameTint ?: Color.Unspecified, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        NatureChange(n, t.body, tint)
    }
}

/** Gap between the name and each stat, and an arrow's size and its gap to the word: [natureChangeDp] measures with these. */
internal const val NATURE_GAP_DP = 6f
internal const val NATURE_ARROW_DP = 12f
internal const val NATURE_ARROW_GAP_DP = 2f

/** Width, in dp, the stat change takes after the name, from the two stat words' widths: two gaps, two arrows and their gaps. */
internal fun natureChangeDp(plusWordDp: Float, minusWordDp: Float): Float =
    2 * (NATURE_GAP_DP + NATURE_ARROW_DP + NATURE_ARROW_GAP_DP) + plusWordDp + minusWordDp

/**
 * "▲Spe ▼Atk" (no brackets): each arrow in its own 12 dp slot beside its word, the raised stat in the success colour and the
 * lowered one in the error colour ([tint] instead, on a selected row); nothing for a neutral nature. The picker rows and every
 * nature field draw it, so the arrows never sit on the letters. Place it in a Row spaced [NATURE_GAP_DP] after the name.
 */
@Composable
internal fun NatureChange(n: Nature, style: TextStyle, tint: Color? = null) {
    val plus = n.plus ?: return
    val minus = n.minus!!
    ArrowStat(PixelIcons.arrowUp, plus.short, tint ?: MaterialTheme.pokiColors.success, style)
    ArrowStat(PixelIcons.arrowDown, minus.short, tint ?: MaterialTheme.colorScheme.error, style)
}

@Composable
private fun ArrowStat(arrow: androidx.compose.ui.graphics.vector.ImageVector, word: String, colour: Color, style: TextStyle) =
    Row(horizontalArrangement = Arrangement.spacedBy(NATURE_ARROW_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(arrow, null, size = NATURE_ARROW_DP.dp, tint = colour)
        Text(word, style = style, color = colour, maxLines = 1, softWrap = false)
    }

/**
 * The one size, in sp, for a list of one-line texts: the largest from [maxSp] down in [stepSp] steps at which every text
 * [fits]; [floorSp] when even that is too big (the longest then ends in an ellipsis).
 */
internal fun commonLineSize(texts: List<String>, maxSp: Float, floorSp: Float, stepSp: Float = 0.5f, fits: (String, Float) -> Boolean): Float {
    var sp = maxSp
    while (sp > floorSp) {
        if (texts.all { fits(it, sp) }) return sp
        sp -= stepSp
    }
    return floorSp
}

@Composable
internal fun NaturePickerPreview(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val usage = SlotUsage(emptyList(), emptyList(), emptyList(), listOf(Nature.CAREFUL to 0.4), emptyList(), live = false, source = shortSource(usageSourceText("Smogon", previewUsageFormat)), pairingGuessed = false)
        Column(Modifier.height(520.dp)) {
            SetNatureBody(Nature.JOLLY, listOf(Nature.CAREFUL, Nature.IMPISH), usage, { listOf(StatDelta(app.pokihelp.core.domain.Stat.ATK, 100, 110)) }, {}, null)
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun NaturePickerSmall() = NaturePickerPreview(false)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun NaturePickerSmallDark() = NaturePickerPreview(true)
