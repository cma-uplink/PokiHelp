package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.pro.PercentText
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.feature.pro.percentText
import app.pokihelp.ui.LocalAppContainer
import kotlin.math.roundToInt

/**
 * The row's second line (UI wave A10): the top item and its share, labelled as a share of that Pokémon's sets ("Sitrus Berry 50% of
 * its sets"), so it never reads as usage; the top move only when no item is known (it fits one line; the Pokémon page lists both).
 * Null when the sets are not loaded.
 */
internal fun usageSetLine(m: UsageMon, data: GameData): String? {
    val item = m.items.filter { it.id.isNotEmpty() }.maxByOrNull { it.p }
        ?.let { "${data.itemsById[it.id]?.name ?: it.id} ${setShareText(it.p)}" }
    return item ?: m.moves.maxByOrNull { it.p }?.let { "${data.movesById[it.id]?.name ?: it.id} ${setShareText(it.p)}" }
}

/** "78% of its sets": a share of one Pokémon's sets, whole percent ("<1%" under one). */
internal fun setShareText(p: Double): String = (if (p > 0 && p < 0.005) "<1%" else "${(p * 100).roundToInt()}%") + " of its sets"

/** The stacked row's rank, before the name on the name line: "#12". */
internal fun stackedRankText(row: UsageRow): String = "#${row.mon.rank}"

/** The stacked row's share, at the end of the name line: "41.4%", or null for a live row, which has no share. */
internal fun stackedShareText(row: UsageRow): String? = if (row.rankOnly) null else percentText(row.mon.usage)

internal enum class UsageLayout { COLUMNS, STACKED }
internal data class UsageRowFit(val layout: UsageLayout, val spark: Boolean)

/**
 * How a row [contentDp] wide is laid out. 96 = sprite 40, chevron 16 and four 10dp gaps; 85 sp = rank 26 and value 59; the name
 * keeps [NAME_MIN_SP]. The trend line (56 and a gap) joins when there is room for it too.
 */
internal fun usageRowFit(contentDp: Float, fontScale: Float): UsageRowFit {
    val columns = contentDp >= 96 + (85 + NAME_MIN_SP) * fontScale
    return UsageRowFit(if (columns) UsageLayout.COLUMNS else UsageLayout.STACKED, columns && contentDp >= 162 + (85 + NAME_MIN_SP) * fontScale)
}

/**
 * What the name gets in a row [contentDp] wide. Stacked rows put the rank ("#20": 24 sp of 13 sp mono) and the share ("41.4%": 40 sp)
 * on the name line with two 16 dp type icons and 6 dp gaps; 50 = sprite 40 and a 10 dp gap.
 */
internal fun usageNameRoom(contentDp: Float, fontScale: Float, share: Boolean = true): Float {
    val fit = usageRowFit(contentDp, fontScale)
    return when (fit.layout) {
        UsageLayout.COLUMNS -> contentDp - 96 - 85 * fontScale - (if (fit.spark) 66 else 0)
        UsageLayout.STACKED -> contentDp - 50 - (24 * fontScale + 6) - 2 * (16 + 6) - (if (share) 40 * fontScale + 6 else 0f)
    }
}

/**
 * One Usage row (frame 50): rank, sprite, name with its types over its set line, trend line, value and a chevron. A row whose
 * sets are not loaded has no set line (no "0%"). The whole row opens the Pokémon.
 * Stacked (narrow or large text): the rank, the name (one line: it shrinks to the caption size, then ends in "…"), its types and
 * the share on the first line; the set line and the trend word on the second. Nothing sits alone on a third line.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MetaUsageRow(row: UsageRow, setLine: String?, fit: UsageRowFit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dense = LocalDenseTokens.current
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val columns = fit.layout == UsageLayout.COLUMNS
    val spoken = row.spoken + (setLine?.let { ", $it" } ?: "")
    val arrow = shownArrow(row)
    Row(
        modifier.fillMaxWidth().heightIn(min = dense.spriteRowMin) // owner rule (2026-12-26): 56 dp holds the two lines; it was 64
            .pixelClickable(onClickLabel = "Open ${row.name}", role = Role.Button, onClick = onClick).peekOnRow(row.species.spriteId)
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(vertical = 6.dp), // text never touches the dividers
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Wisp idea 10: the rank arrow sits under the rank it changed.
        if (columns) Column(Modifier.width(with(density) { 26.sp.toDp() }), horizontalAlignment = Alignment.End) {
            Text("${row.mon.rank}", style = t.body, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            arrow?.let { RankArrowText(it) }
        }
        SpriteSlot(row.species.spriteId, row.species.types.first(), dense.listSprite, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (columns) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(breakAfterHyphen(glueShortTail(row.name)), Modifier.realName(row.name), style = t.body, fontWeight = FontWeight.SemiBold)
                    row.species.types.forEach { TypeIcon(it) }
                }
                if (setLine != null) Text(setLine, style = t.body, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    // The name takes what the rank, types and share leave, and no more, so the types follow it.
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stackedRankText(row), style = t.numberDense, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        FitText(row.name, t.body, Modifier.weight(1f, fill = false).realName(row.name), fontWeight = FontWeight.SemiBold)
                        row.species.types.forEach { TypeIcon(it) }
                    }
                    if (stackedShareText(row) != null) PercentText(row.mon.usage)
                }
                if (setLine != null || row.mover != null || arrow != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    arrow?.let { RankArrowText(it) } // under the "#12" it changed
                    setLine?.let { FitText(it, t.body, Modifier.weight(1f, fill = false), color = muted) }
                    row.mover?.let { TrendWord(it.kind, it.delta, places = it.places) }
                }
            }
        }
        if (columns) {
            if (fit.spark) TrendLine(row.mon.trend)
            Column(Modifier.width(with(density) { 59.sp.toDp() }), horizontalAlignment = Alignment.End) {
                if (!row.rankOnly) PercentText(row.mon.usage)
                row.mover?.let { TrendWord(it.kind, it.delta, places = it.places) }
            }
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            PixelIcon(PixelIcons.chevronRight, null, Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f }, size = Dense.glyph, tint = muted)
        }
    }
}

/** The Usage tab was opened: ask for the live top 20's sets (BattleDataSource keeps it to one request a day each). Nothing on a passive screen calls this. */
@Composable
internal fun AskForTopSets(data: GameData, doubles: Boolean) {
    if (LocalInspectionMode.current) return // previews and screenshot tests: no app container, nothing to load
    val container = LocalAppContainer.current
    LaunchedEffect(container, data, doubles) { loadWhenRanked(container.meta, container.appScope, data, doubles, TOP_THREATS) }
}
