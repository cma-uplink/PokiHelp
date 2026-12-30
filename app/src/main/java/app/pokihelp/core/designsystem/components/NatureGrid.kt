package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.DEFAULT_NATURE
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.inChampions
import kotlin.math.roundToInt

/** The five stats a nature can raise or lower (never HP), in grid order. */
internal val NATURE_STATS: List<Stat> = listOf(Stat.ATK, Stat.DEF, Stat.SPA, Stat.SPD, Stat.SPE)

/**
 * The nature in row [plus] / column [minus], as the game's own table has it: Serious, the one neutral nature, stands in the first place;
 * the other places where a stat would raise and lower itself are empty (null).
 */
internal fun natureAt(plus: Stat, minus: Stat): Nature? = when {
    plus != minus -> Nature.entries.first { it.plus == plus && it.minus == minus }
    plus == NATURE_STATS.first() -> Nature.SERIOUS
    else -> null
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

/** From this width the table spells its stats out ("Sp. Atk"); under it they are short ("SpA"). */
private val WIDE_TABLE = 440.dp

/**
 * The natures as the game shows them (owner 2026-12-29): one table, the stat raised down the side with an up arrow, the stat lowered
 * across the top with a down arrow, and a tile for each nature where the two meet. The whole table shows at once; a tap calls [onPick].
 * [share]: the part of the species' sets that run a nature, under its name. [spoken] is what TalkBack says for a tile. [row] is a row's height; [tight] has the smaller gaps for a phone on its side.
 */
@Composable
fun NatureGrid(current: Nature, onPick: (Nature) -> Unit, modifier: Modifier = Modifier, share: Map<Nature, Double> = emptyMap(), row: Dp = 48.dp, tight: Boolean = false, spoken: (Nature) -> String = ::natureSpoken) =
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_TABLE
        val tile = (maxWidth - GAP * NATURE_STATS.size) / (NATURE_STATS.size + SIDE)
        val name = tableStyle(MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium), CHAMPIONS_NATURES.map { it.displayName }, tile - 6.dp)
        val head = tableStyle(MaterialTheme.pokiType.label, NATURE_STATS.map { if (wide) statWord(it) else it.short }, tile * SIDE - 18.dp)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (tight) TIGHT_GAP else GAP)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Spacer(Modifier.weight(SIDE))
                NATURE_STATS.forEach { StatHead(it, raise = false, wide, head, Modifier.weight(1f).height(if (tight) TIGHT_HEAD else 28.dp)) }
            }
            NATURE_STATS.forEach { plus ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    StatHead(plus, raise = true, wide, head, Modifier.weight(SIDE).height(row))
                    NATURE_STATS.forEach { minus ->
                        val n = natureAt(plus, minus)
                        if (n == null) Box(Modifier.weight(1f).height(row).background(MaterialTheme.pokiColors.track.copy(alpha = 0.5f), PixelShapes.c4))
                        else NatureTile(n, n == current, share[n], spoken(n), name, { onPick(n) }, Modifier.weight(1f).height(row))
                    }
                }
            }
        }
    }

private val GAP = 4.dp
private val TIGHT_GAP = 2.dp
private val TIGHT_HEAD = 22.dp

/** The height of a row of the [tight] table that shows whole in [room] (a phone on its side): 48dp, down to 40 on the lowest screens. */
fun natureRowFor(room: Dp): Dp = ((room - TIGHT_HEAD - TIGHT_GAP * NATURE_STATS.size) / NATURE_STATS.size).coerceIn(40.dp, 48.dp)

/** The side heads' width beside a tile's 1. */
private const val SIDE = 0.9f

/** [style], smaller where the longest of [words] needs it to stand in [room]: one size for the whole table, and no word is ever cut. */
@Composable
private fun tableStyle(style: TextStyle, words: List<String>, room: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val px = with(LocalDensity.current) { room.toPx() }
    return remember(style, words, px, measurer) {
        val widest = words.maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }
        if (widest <= px) style else style.copy(fontSize = style.fontSize * (px / widest) * 0.98f)
    }
}

/** A row's or column's stat with its arrow: up and green where it is raised, down and red where it is lowered. */
@Composable
private fun StatHead(stat: Stat, raise: Boolean, wide: Boolean, style: TextStyle, modifier: Modifier) {
    val ink = if (raise) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.error
    Row(
        modifier.background(MaterialTheme.colorScheme.surfaceContainer, PixelShapes.c4).clearAndSetSemantics { contentDescription = (if (raise) "Raises " else "Lowers ") + statWord(stat) },
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelGlyph(if (raise) Glyphs.raise else Glyphs.lower, tint = ink)
        Text(if (wide) statWord(stat) else stat.short, style = style, color = ink, maxLines = 1, softWrap = false)
    }
}

private fun statWord(s: Stat) = when (s) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"; Stat.SPA -> "Sp. Atk"; Stat.SPD -> "Sp. Def"; Stat.SPE -> "Speed"
}

@Composable
private fun NatureTile(n: Nature, on: Boolean, share: Double?, spoken: String, style: TextStyle, onPick: () -> Unit, modifier: Modifier) {
    val pick = MaterialTheme.selection
    PixelSurface(
        modifier.semantics { selected = on; contentDescription = spoken }, shape = PixelShapes.c4,
        // UI audit A1: the picked nature is the selection ink with its notch, not gold.
        color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, contentColor = if (on) pick.content else MaterialTheme.colorScheme.onSurface,
        shadow = if (on) 0.dp else 2.dp, onClick = onPick, role = Role.RadioButton,
    ) {
        // The tile's description already says it all: the visible text stays out of TalkBack.
        Column(Modifier.align(Alignment.Center).padding(horizontal = 1.dp).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(n.displayName, style = style, maxLines = 1, softWrap = false)
            if (share != null && share >= 0.01) Text("${(share * 100).roundToInt()}%", style = MaterialTheme.pokiType.caption, color = if (on) pick.content else MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false)
        }
        if (on) SelectedNotch(inset = 2.dp)
    }
}
