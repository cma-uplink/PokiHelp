package app.pokihelp.feature.teams.page

import androidx.compose.ui.graphics.Color
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.natureSearchHint
import app.pokihelp.feature.teams.PICKER_NATURES
import app.pokihelp.core.domain.inChampions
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
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.valueInk
import app.pokihelp.feature.teams.StatChangeLine
import app.pokihelp.feature.teams.filterByName
import app.pokihelp.feature.teams.natureGroups
import app.pokihelp.feature.teams.natureHint

/**
 * The team editor's nature picker (spec 30): the [recommended] natures first (what players use, then what its role wants), then
 * the rest by the stat they raise. Every row shows the real level-50 change from the current nature ([deltas]) and, with usage, its share.
 * Smogon shares are summed from spreads, so they carry a "+" (a lower bound), as the chips do.
 */
@Composable
internal fun SetNatureSheet(
    current: Nature, recommended: List<Nature>, usage: SlotUsage?, deltas: (Nature) -> List<StatDelta>, onPick: (Nature) -> Unit, onDismiss: () -> Unit,
) = PixelBottomSheet(onDismiss, title = "Choose nature") { SetNatureBody(current, recommended, usage, deltas, onPick) }

@Composable
private fun ColumnScope.SetNatureBody(current: Nature, recommended: List<Nature>, usage: SlotUsage?, deltas: (Nature) -> List<StatDelta>, onPick: (Nature) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val sections = remember(query, recommended) {
        if (query.isBlank()) (listOf(RECOMMENDED to recommended) + natureGroups().map { (h, l) -> h to l.filter { it !in recommended } }).filter { it.second.isNotEmpty() }.map { it.first as String? to it.second }
        else listOf<Pair<String?, List<Nature>>>(null to filterByName(PICKER_NATURES, query) { it.displayName }.sortedBy { !it.inChampions })
    }
    val share = remember(usage) { usage?.natures.orEmpty().associate { it.first to it.second } }
    // Every row's stat change at one size: the size the longest line (of the whole list, searched or not) needs in a row.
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
        note = { header -> if (header == RECOMMENDED && usage != null && recommended.any { it in share }) UsageSourceLine(usage.live, usage.source, Modifier.padding(bottom = 8.dp)) },
    ) { n ->
        val t = MaterialTheme.pokiType
        val selected = n == current
        val available = n.inChampions // the four Champions lacks: greyed, the items' "Not in Champions yet" mark, can't be picked
        PickRow(
            selected, { onPick(n) }, enabled = available,
            trailing = share[n]?.let { s -> { Text("${Math.round(s * 100)}%" + if (usage?.live == false) "+" else "", style = t.numberMid, color = valueInk(onGold = selected)) } },
        ) { muted ->
            Text(n.displayName, style = t.body, fontWeight = FontWeight.SemiBold, color = if (available) Color.Unspecified else muted)
            if (!available) NotInChampionsNote(muted)
            else {
                if (n.plus != null) StatChangeLine(n, if (selected) muted else null)
                // One line, the same size in every row (it wrapped before "→ 110" at 360 dp x 1.3); an ellipsis only below the floor.
                if (n != current) deltas(n).takeIf { it.isNotEmpty() }?.let { d ->
                    Text(
                        d.joinToString(" · ", transform = ::deltaText), Modifier.fillMaxWidth().onSizeChanged { if (lineWidth == 0 || it.width < lineWidth) lineWidth = it.width },
                        style = t.numberDense.copy(fontSize = lineSize), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(natureHint(n), style = t.body, color = muted)
            }
        }
    }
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
private fun NaturePickerPreview(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val usage = SlotUsage(emptyList(), emptyList(), emptyList(), listOf(Nature.CAREFUL to 0.4), emptyList(), live = false, source = shortSource(usageSourceText("Smogon", previewUsageFormat)), pairingGuessed = false)
        Column(Modifier.height(520.dp)) {
            SetNatureBody(Nature.JOLLY, listOf(Nature.CAREFUL, Nature.IMPISH), usage, { listOf(StatDelta(app.pokihelp.core.domain.Stat.ATK, 100, 110)) }, {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun NaturePickerSmall() = NaturePickerPreview(false)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun NaturePickerSmallDark() = NaturePickerPreview(true)
