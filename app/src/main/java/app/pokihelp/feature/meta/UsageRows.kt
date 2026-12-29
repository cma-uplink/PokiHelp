package app.pokihelp.feature.meta

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.components.RankedPokemonRow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.percentText
import app.pokihelp.ui.LocalAppContainer
import kotlin.math.roundToInt

/**
 * The row's second line: the most used item and its share of that Pokémon's own sets ("White Herb 43%"); the top move only when no
 * item is known. Null when the sets are not loaded.
 */
internal fun usageSetLine(m: UsageMon, data: GameData): String? {
    val item = m.items.filter { it.id.isNotEmpty() }.maxByOrNull { it.p }
        ?.let { "${data.itemsById[it.id]?.name ?: it.id} ${setShareText(it.p)}" }
    return item ?: m.moves.maxByOrNull { it.p }?.let { "${data.movesById[it.id]?.name ?: it.id} ${setShareText(it.p)}" }
}

/** "78%": a share of one Pokémon's sets, in whole percent ("<1%" under one). */
internal fun setShareText(p: Double): String = if (p > 0 && p < 0.005) "<1%" else "${(p * 100).roundToInt()}%"

/**
 * One Usage row (M1): the rank with its places moved, the sprite, the name with its types over its set line, the share over its change
 * in points, and the arrow. A live row has no share, so it ends after the name and its change is the places under the rank. The whole
 * row opens the Pokémon; a long press peeks. [trend] adds the line of its last months before the share, where there is room ([trendFits]).
 */
@Composable
internal fun MetaUsageRow(row: UsageRow, setLine: String?, onClick: () -> Unit, modifier: Modifier = Modifier, trend: Boolean = false) = RankedPokemonRow(
    row.mon.rank, row.name, row.species.types, row.species.spriteId, row.spoken + (setLine?.let { ", $it of its sets" } ?: ""), onClick, modifier, setLine,
    rankMove = shownArrow(row)?.let { { RankArrowText(it) } },
    middle = if (trend && trendPoints(row.mon.trend) != null) { { TrendLine(row.mon.trend) } } else null,
    value = if (row.rankOnly) null else { {
        Text(percentText(row.mon.usage), style = MaterialTheme.pokiType.numberDense, maxLines = 1, softWrap = false)
        row.mover?.let { MoverChange(it) }
    } },
)

/** Rows this wide have room for the trend line beside the name: a 411dp phone at the normal text size, not a 360dp one. */
internal fun trendFits(rowDp: Float, fontScale: Float): Boolean = rowDp >= 162 + 215 * fontScale

/** What the share after an item or a move is of. */
const val SET_SHARE_NOTE = "The item under a name is the one it holds most, with its share of that Pokémon's own sets. It is not a share of all teams."

/** The Usage tab was opened: ask for the live top 20's sets (BattleDataSource keeps it to one request a day each). Nothing on a passive screen calls this. */
@Composable
internal fun AskForTopSets(data: GameData, doubles: Boolean) {
    if (LocalInspectionMode.current) return // previews and screenshot tests: no app container, nothing to load
    val container = LocalAppContainer.current
    LaunchedEffect(container, data, doubles) { loadWhenRanked(container.meta, container.appScope, data, doubles, TOP_THREATS) }
}
