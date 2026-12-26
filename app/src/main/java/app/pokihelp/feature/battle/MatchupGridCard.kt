package app.pokihelp.feature.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.brain.GridCell
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.MatchupGrid
import app.pokihelp.core.domain.brain.gridSpoken
import app.pokihelp.core.domain.brain.orderLine
import app.pokihelp.feature.calc.FitText

const val MATCHUP_GRID_TITLE = "Matchup grid"
const val TRICK_ROOM_CHIP = "Trick Room"

val MATCHUP_GRID_HELP = HelpTopic(
    MATCHUP_GRID_TITLE,
    listOf("Each square is one of yours against one of theirs, one on one: what you deal against what you take, and who moves first. A guide, not a prediction. Trick Room flips who moves first."),
)

/** The row sprites' column: a 40dp sprite tile. */
private val GRID_SPRITE_COL = 40.dp
private val GRID_GAP = 4.dp
/** Each square is a tap target: 44dp tall even when a 360dp phone leaves it 40dp wide. */
private val GRID_CELL_HEIGHT = 44.dp
private val GRID_SPRITE = 36.dp
private val GRID_CELL_MAX = 56.dp
private val GRID_ARROW = 14.dp

/**
 * "Which of mine handles which of theirs": your Pokémon down the side, theirs along the top, one square per pair, toned
 * Strong to Weak with arrows (never colour alone). Tap a square for its moves and who moves first; the planner's picks are
 * marked with a check. Open at first; the header's chevron folds it. The Trick Room chip over the grid reverses who moves
 * first in every square ([trickRoom], toggled by [onTrickRoom]); [grid] is already made for it.
 */
@Composable
internal fun MatchupGridCard(
    data: GameData, grid: MatchupGrid, mine: List<TeamSlot>, foes: List<TeamSlot?>, picked: Set<Int>,
    trickRoom: Boolean = false, onTrickRoom: () -> Unit = {},
) {
    var open by rememberSaveable { mutableStateOf(true) }
    // The tapped square as row * 8 + column; -1: none.
    var chosen by rememberSaveable(grid.rows, grid.cols) { mutableIntStateOf(-1) }
    val markPicks = picked.isNotEmpty() && picked.size < grid.rows.size
    SectionCard(
        MATCHUP_GRID_TITLE,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HelpButton(MATCHUP_GRID_HELP, boxed = false)
                Box(
                    Modifier.size(48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide" else "Show") { open = !open }
                        .semantics {
                            contentDescription = if (open) "Hide matchup grid" else "Show matchup grid"
                            stateDescription = if (open) "Expanded" else "Collapsed"
                        },
                    contentAlignment = Alignment.Center,
                ) { PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null) }
            }
        },
    ) {
        if (!open) return@SectionCard
        PixelFilterChip(TRICK_ROOM_CHIP, trickRoom, onTrickRoom, leading = { FieldIcon(FieldIcons.trickRoom) })
        fun myName(r: Int) = mine.getOrNull(grid.rows[r])?.let { nameOf(data, it) }.orEmpty()
        fun theirName(c: Int) = foes.getOrNull(c)?.let { nameOf(data, it) }.orEmpty()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val n = grid.cols.size
            val cell = ((maxWidth - GRID_SPRITE_COL - GRID_GAP * n) / n).coerceAtMost(GRID_CELL_MAX)
            Column(verticalArrangement = Arrangement.spacedBy(GRID_GAP)) {
                Row(horizontalArrangement = Arrangement.spacedBy(GRID_GAP)) {
                    Spacer(Modifier.width(GRID_SPRITE_COL))
                    grid.cols.indices.forEach { c ->
                        Box(Modifier.width(cell).height(GRID_SPRITE).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                            GridSprite(data, foes.getOrNull(c), GRID_SPRITE.coerceAtMost(cell))
                        }
                    }
                }
                grid.rows.forEachIndexed { r, slot ->
                    Row(horizontalArrangement = Arrangement.spacedBy(GRID_GAP), verticalAlignment = Alignment.CenterVertically) {
                        RowSprite(data, mine.getOrNull(slot), markPicks && slot in picked, picked.size, myName(r))
                        grid.cells[r].forEachIndexed { c, square ->
                            val index = r * 8 + c
                            GridSquare(square, cell, chosen == index, gridSpoken(myName(r), theirName(c), square.tone, square.order)) {
                                chosen = if (chosen == index) -1 else index
                            }
                        }
                    }
                }
            }
        }
        val r = chosen / 8
        val c = chosen % 8
        val square = grid.cells.getOrNull(r)?.getOrNull(c)
        if (chosen >= 0 && square != null) SquareDetail(data, myName(r), theirName(c), square)
    }
}

@Composable
private fun GridSprite(data: GameData, slot: TeamSlot?, size: Dp) {
    val sp = slot?.speciesId?.let(data.speciesById::get) ?: return
    SpriteSlot(sp.spriteId, sp.types.first(), size, shiny = slot.shiny, contentDescription = null)
}

/** A row's sprite; one of the planner's picks gets a framed tile and a check in its corner. */
@Composable
private fun RowSprite(data: GameData, slot: TeamSlot?, picked: Boolean, pickSize: Int, name: String) {
    // UI audit A1: a pick is framed and checked in the selection ink, not gold.
    val ink = MaterialTheme.selection.fill
    val frame = if (picked) Modifier.pixelSurface(PixelShapes.c2, MaterialTheme.pokiColors.raisedFill, ink) else Modifier
    Box(
        Modifier.width(GRID_SPRITE_COL).height(GRID_CELL_HEIGHT).then(frame).semantics { contentDescription = gridRowSpoken(name, picked, pickSize) },
        contentAlignment = Alignment.Center,
    ) {
        GridSprite(data, slot, GRID_SPRITE)
        if (picked) PixelImage(PixelIcons.check, 10.dp, null, Modifier.align(Alignment.TopEnd).padding(1.dp), tint = ink)
    }
}

@Composable
private fun toneColours(tone: GridTone): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    return when (tone) {
        GridTone.STRONG -> x.success to x.onSuccess
        GridTone.GOOD -> x.successContainer to x.onSuccessContainer
        GridTone.EVEN -> c.surfaceContainerHigh to c.onSurface
        GridTone.BAD -> x.warningContainer to x.onWarningContainer
        GridTone.WEAK -> c.errorContainer to c.onErrorContainer
    }
}

/** One square: its tone's fill and arrows (up for Strong and Good, a bar for Even, down for Bad and Weak). The tapped one gets a double edge. */
@Composable
private fun GridSquare(square: GridCell, width: Dp, chosen: Boolean, spoken: String, onTap: () -> Unit) {
    val (fill, ink) = toneColours(square.tone)
    val edge = if (chosen) MaterialTheme.selection.fill else MaterialTheme.colorScheme.outline
    Box(
        Modifier.width(width).height(GRID_CELL_HEIGHT).pixelSurface(PixelShapes.c2, fill, edge)
            .pixelClickable(role = Role.Button, onClickLabel = if (chosen) "Hide details" else "Show details", onClick = onTap)
            .semantics { contentDescription = spoken; selected = chosen },
        contentAlignment = Alignment.Center,
    ) {
        if (chosen) Box(Modifier.matchParentSize().padding(2.dp).pixelSurface(PixelShapes.c2, Color.Transparent, edge))
        val icon = when (square.tone) { GridTone.STRONG, GridTone.GOOD -> PixelIcons.arrowUp; GridTone.EVEN -> PixelIcons.minus; else -> PixelIcons.arrowDown }
        Row {
            repeat(maxOf(1, square.tone.arrows)) { PixelImage(icon, GRID_ARROW, null, tint = ink) }
        }
    }
}

/** The tapped square in words: who against whom and its tone, both best moves with their range, and who moves first. */
@Composable
private fun SquareDetail(data: GameData, mine: String, theirs: String, square: GridCell) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FitText("$mine vs $theirs: ${square.tone.label}", MaterialTheme.pokiType.cardTitle, Modifier.fillMaxWidth())
        FitText(gridSideLine(data, "You", square.mine), MaterialTheme.pokiType.body, Modifier.fillMaxWidth())
        FitText(gridSideLine(data, "They", square.theirs), MaterialTheme.pokiType.body, Modifier.fillMaxWidth())
        FitText(orderLine(square.order), MaterialTheme.pokiType.body, Modifier.fillMaxWidth(), color = muted)
    }
}
