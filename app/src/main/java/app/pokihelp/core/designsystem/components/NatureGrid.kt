package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.domain.inChampions
import app.pokihelp.core.domain.NOT_IN_CHAMPIONS_NATURES
import app.pokihelp.core.domain.DEFAULT_NATURE
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.FitText

/** The five stats a nature can raise or lower (never HP), in grid order. */
internal val NATURE_STATS: List<Stat> = listOf(Stat.ATK, Stat.DEF, Stat.SPA, Stat.SPD, Stat.SPE)

/**
 * The nature in row [plus] / column [minus]. The diagonal (same stat both ways) is the neutral nature that stat stands for:
 * Hardy (Atk), Docile (Def), Bashful (SpA), Quirky (SpD), Serious (Spe). Champions has only Serious; the grid shows the other
 * four greyed so it keeps its shape ([NatureGrid]).
 */
internal fun natureAt(plus: Stat, minus: Stat): Nature =
    if (plus != minus) Nature.entries.first { it.plus == plus && it.minus == minus }
    else when (plus) {
        Stat.ATK -> Nature.HARDY; Stat.DEF -> Nature.DOCILE; Stat.SPA -> Nature.BASHFUL
        Stat.SPD -> Nature.QUIRKY; else -> Nature.SERIOUS
    }

/** "Nature: Adamant · +Atk −SpA", or "Nature: Serious · neutral" for a neutral nature (null counts as Serious). */
fun natureButtonLabel(n: Nature?): String {
    val nature = n ?: DEFAULT_NATURE
    val plus = nature.plus ?: return "Nature: ${nature.displayName} · neutral"
    return "Nature: ${nature.displayName} · +${plus.short} −${nature.minus!!.short}"
}

/** What TalkBack says for a grid cell: "Adamant, raises Atk, lowers SpA", "Serious, neutral", or "Hardy, neutral, not in Champions". */
fun natureSpoken(n: Nature): String {
    val plus = n.plus ?: return "${n.displayName}, neutral" + if (n.inChampions) "" else ", not in Champions"
    return "${n.displayName}, raises ${plus.short}, lowers ${n.minus!!.short}"
}

/** The mark beside a stat's label: ▲ for the raised stat, ▼ for the lowered one, otherwise nothing. */
fun statMark(stat: Stat, plus: Stat?, minus: Stat?): String = when (stat) {
    plus -> "▲"
    minus -> "▼"
    else -> ""
}

/**
 * All 25 natures as a 5×5 grid: rows are the stat raised (+10%), columns the stat lowered (−10%); the diagonal is the five
 * neutral natures. [current] is highlighted; a tap calls [onPick]. Cells are at least 48 dp tall and names shrink to fit.
 * The four Champions lacks (Hardy, Docile, Bashful, Quirky) are greyed and can't be tapped; a line under the grid says why,
 * with the items' cross mark.
 */
@Composable
fun NatureGrid(current: Nature, onPick: (Nature) -> Unit, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f))
            NATURE_STATS.forEach { s ->
                Box(Modifier.weight(1f).clearAndSetSemantics { contentDescription = "Lowers ${s.short}" }, contentAlignment = Alignment.Center) {
                    FitText("−${s.short}", t.caption, color = ink, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        NATURE_STATS.forEach { plus ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).clearAndSetSemantics { contentDescription = "Raises ${plus.short}" }) {
                    FitText("+${plus.short}", t.caption, color = ink, fontWeight = FontWeight.SemiBold)
                }
                NATURE_STATS.forEach { minus ->
                    val n = natureAt(plus, minus)
                    val on = n == current
                    val available = n.inChampions
                    val c = MaterialTheme.colorScheme
                    PixelSurface(
                        Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = on; contentDescription = natureSpoken(n) },
                        shape = PixelShapes.c4,
                        // UI audit A1: the picked nature is the selection ink with its notch, not gold.
                        color = if (on) MaterialTheme.selection.fill else MaterialTheme.pokiColors.raisedFill,
                        contentColor = if (on) MaterialTheme.selection.content else c.onSurface,
                        shadow = if (on || !available) 0.dp else 2.dp,
                        onClick = { onPick(n) },
                        enabled = available,
                    ) {
                        // The cell's description already says the name: the visible text stays out of TalkBack.
                        FitText(n.displayName, t.body, Modifier.align(Alignment.Center).padding(horizontal = 2.dp).clearAndSetSemantics {}, fontWeight = if (on) FontWeight.Bold else null)
                        if (on) SelectedNotch(inset = 2.dp)
                    }
                }
            }
        }
        if (NOT_IN_CHAMPIONS_NATURES.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.cross, null, tint = ink)
                FitText(GREYED_NATURES_NOTE, t.body, color = ink)
            }
        }
    }
}

/** The line under [NatureGrid]: the greyed cells are natures Champions does not have. */
internal const val GREYED_NATURES_NOTE = "Greyed: not in Champions yet"
