package app.pokihelp.feature.search

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.designsystem.components.firstFitting
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName

private val SHELF_ITEM_WIDTH = 80.dp

/**
 * (tiles per view, tile width px): as many tiles of at least [minTilePx] as fit [availPx] with [gapPx] gaps, stretched to fill it
 * exactly, so the shelf at rest never shows a tile cut at the edge. At least one tile.
 */
internal fun shelfColumns(availPx: Int, minTilePx: Int, gapPx: Int): Pair<Int, Int> {
    val n = ((availPx + gapPx) / (minTilePx + gapPx).coerceAtLeast(1)).coerceAtLeast(1)
    return n to (availPx - gapPx * (n - 1)) / n
}

/** Name style and item width for a shelf item: the biggest style whose widest word fits the base width, else the smallest style with the item widened to that word. */
internal fun shelfNameFit(widestWordPx: List<Int>, basePx: Int): Pair<Int, Int> {
    val i = firstFitting(widestWordPx, basePx)
    return if (i >= 0) i to basePx else widestWordPx.lastIndex to widestWordPx.last()
}

/** Per style, the widest word of any name in the shelf, so one style (and width) serves every item. */
internal fun shelfWidest(perNameWidestPx: List<List<Int>>): List<Int> =
    perNameWidestPx.first().indices.map { i -> perNameWidestPx.maxOf { it[i] } }

/**
 * The Pokémon opened last, on the search page: a row of sprites with names (centred under the sprite, wrapping only at spaces and
 * after hyphens, never truncated). The row shows whole tiles only: equal tiles fill the width and a fling snaps to a tile.
 */
@Composable
fun RecentPokemon(list: List<Species>, onOpenPokemon: (String) -> Unit, pad: Dp) {
    if (list.isEmpty()) return
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Name styles, biggest first: body, else caption when a word does not fit. One style for the whole list, so names look alike.
    val styles = remember(t) { listOf(t.body.copy(fontWeight = FontWeight.Medium), t.caption.copy(fontWeight = FontWeight.Medium)) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Box(Modifier.padding(horizontal = pad).heightIn(min = 32.dp).semantics { heading() }, contentAlignment = Alignment.CenterStart) {
            Text("Recent Pokémon", style = t.cardTitle)
        }
        val (styleIndex, widthPx) = remember(list, styles, density, measurer) {
            val widest = shelfWidest(list.map { s -> styles.map { st -> nameWords(displayName(s)).maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } } })
            shelfNameFit(widest, with(density) { SHELF_ITEM_WIDTH.roundToPx() })
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Whole tiles only: the visible width splits into equal tiles, and a fling snaps to a tile edge.
            val (_, tilePx) = with(density) { shelfColumns((maxWidth - pad * 2).roundToPx(), widthPx, Spacing.sm.roundToPx()) }
            val shelf = rememberLazyListState()
            LazyRow(
                state = shelf, flingBehavior = rememberSnapFlingBehavior(shelf, SnapPosition.Start),
                contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(list, key = { it.id }) { s ->
                    Column(
                        Modifier.width(with(density) { tilePx.toDp() }).heightIn(min = Dense.rowMin).pixelClickable(role = Role.Button) { onOpenPokemon(s.id) }
                            .padding(vertical = Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs), horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SpriteSlot(s.spriteId, s.types.first(), 48.dp, contentDescription = null)
                        Text(breakAfterHyphen(displayName(s)), Modifier.fillMaxWidth().realName(displayName(s)), style = styles[styleIndex], textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
