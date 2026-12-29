package app.pokihelp.feature.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.MatchupSquare
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.components.verdictGlyph
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.domain.brain.GridCell
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.MatchupGrid
import app.pokihelp.core.domain.brain.gridSpoken

const val MATCHUP_GRID_TITLE = "Matchup grid"
const val TRICK_ROOM_CHIP = "Trick Room"

/** What the grid's squares say, for the page's "?". */
const val MATCHUP_GRID_HELP = "Each square is one of yours against one of theirs, one on one: what you deal against what you take, and who moves first. Two marks: a clear win or loss. A guide, not a prediction. Trick Room flips who moves first."

/** Your sprites' column. */
private val GRID_SPRITE_COL = 40.dp
private val GRID_GAP = 4.dp
private val GRID_CELL = 44.dp
/** On a tablet: bigger squares, twice the space between their columns. */
private val GRID_CELL_WIDE = 56.dp

/**
 * "Which of mine handles which of theirs" (V2): the Trick Room switch, what the marks mean, your Pokémon down the side, theirs along the
 * top, one square per pair, and the tapped square in words. [trickRoom] reverses who moves first in every square; [grid] is already
 * made for it, and squares whose mark changed ([changed]) blink once. [picked]: your [picked] four, said by TalkBack. [wide]: a tablet's pane.
 */
@Composable
internal fun MatchupGridBlock(
    data: GameData, grid: MatchupGrid, mine: List<TeamSlot>, foes: List<TeamSlot?>, picked: Set<Int>,
    trickRoom: Boolean, onTrickRoom: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false, changed: Set<Pair<Int, Int>> = emptySet(),
) = Column(modifier) {
    // The tapped square as row * 8 + column; -1: none.
    var chosen by rememberSaveable(grid.rows, grid.cols) { mutableIntStateOf(-1) }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(trickRoom, role = Role.Switch) { onTrickRoom() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(TRICK_ROOM_CHIP, Modifier.weight(1f), style = t.cardTitle)
        PixelSwitch(trickRoom, null)
    }
    if (!wide) {
        PixelDivider()
        Row(Modifier.heightIn(min = 32.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            listOf(StatusTone.GOOD to "You win", StatusTone.WARN to "Even", StatusTone.BAD to "They win").forEach { (tone, word) ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val glyph = verdictGlyph(tone)
                    PixelGlyph(glyph, when (tone) { StatusTone.GOOD -> 9.dp; StatusTone.WARN -> 5.dp; else -> 10.dp }, tint = statusInk(tone))
                    Text(word, style = t.caption, color = soft)
                }
            }
        }
    }
    fun myName(r: Int) = mine.getOrNull(grid.rows[r])?.let { nameOf(data, it) }.orEmpty()
    fun theirName(c: Int) = foes.getOrNull(c)?.let { nameOf(data, it) }.orEmpty()
    val blink = rememberBlink(trickRoom)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = grid.cols.size
        val side = if (wide) GRID_CELL_WIDE else GRID_CELL
        val least = if (wide) GRID_GAP * 2 else GRID_GAP
        val cell = ((maxWidth - GRID_SPRITE_COL - least * n) / n).coerceAtMost(side)
        val sprite = if (wide) Sprites.row else Sprites.inline
        Column(verticalArrangement = Arrangement.spacedBy(GRID_GAP)) {
            Row(horizontalArrangement = Arrangement.spacedBy(least), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(GRID_SPRITE_COL))
                grid.cols.indices.forEach { c ->
                    Box(Modifier.width(cell).height(sprite).clearAndSetSemantics {}, contentAlignment = Alignment.Center) { GridSprite(data, foes.getOrNull(c), sprite) }
                }
            }
            grid.rows.forEachIndexed { r, slot ->
                Row(horizontalArrangement = Arrangement.spacedBy(least), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(GRID_SPRITE_COL).height(side).semantics { contentDescription = gridRowSpoken(myName(r), slot in picked, picked.size) },
                        contentAlignment = Alignment.CenterStart,
                    ) { GridSprite(data, mine.getOrNull(slot), sprite) }
                    grid.cells[r].forEachIndexed { c, square ->
                        val index = r * 8 + c
                        MatchupSquare(
                            gridTone(square.tone), gridSpoken(myName(r), theirName(c), square.tone, square.order), { chosen = if (chosen == index) -1 else index },
                            if (r to c in changed) Modifier.graphicsLayer { alpha = blink.value } else Modifier,
                            strong = square.tone.arrows == 2, chosen = chosen == index, side = side, width = cell,
                        )
                    }
                }
            }
        }
    }
    val square = grid.cells.getOrNull(chosen / 8)?.getOrNull(chosen % 8)
    if (chosen >= 0 && square != null) SquareDetail(data, myName(chosen / 8), theirName(chosen % 8), square, trickRoom)
}

/** Down to nothing and back within 200ms whenever [trickRoom] changes; still at the first show and with Reduce motion. */
@Composable
private fun rememberBlink(trickRoom: Boolean): Animatable<Float, *> {
    val blink = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    val still = rememberReducedMotion()
    LaunchedEffect(trickRoom) {
        if (first[0] || still) { first[0] = false; return@LaunchedEffect }
        blink.animateTo(0f, androidx.compose.animation.core.tween(100))
        blink.animateTo(1f, androidx.compose.animation.core.tween(100))
    }
    return blink
}

@Composable
private fun GridSprite(data: GameData, slot: TeamSlot?, size: Dp) {
    val sp = slot?.speciesId?.let(data.speciesById::get) ?: return
    SpriteSlot(sp.spriteId, sp.types.first(), size, shiny = slot.shiny, contentDescription = null)
}

/** The tapped square in words: who beats whom, both best moves with their range, and who moves first. */
@Composable
private fun SquareDetail(data: GameData, mine: String, theirs: String, square: GridCell, trickRoom: Boolean) = Column(
    Modifier.fillMaxWidth().padding(top = Spacing.md).semantics(mergeDescendants = true) {},
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val tone = gridTone(square.tone)
    Row(Modifier.heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(verdictGlyph(tone), tint = statusInk(tone))
        Text(squareTitle(mine, theirs, square.tone), style = t.cardTitle)
    }
    Text(squareHits(data, square), style = t.body, color = soft)
    Text(squareOrder(mine, theirs, square, trickRoom), style = t.body, color = soft)
}

/** The tone of a square: five grades on three colours, the outer two with a second mark ([MatchupSquare]). */
private fun gridTone(tone: GridTone): StatusTone = when (tone) {
    GridTone.STRONG, GridTone.GOOD -> StatusTone.GOOD
    GridTone.EVEN -> StatusTone.WARN
    GridTone.BAD, GridTone.WEAK -> StatusTone.BAD
}
