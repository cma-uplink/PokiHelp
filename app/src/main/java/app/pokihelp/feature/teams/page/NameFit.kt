package app.pokihelp.feature.teams.page

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How a one-line name sits in its room: at its size, shrunk to the floor, or (the last resort) cut with "…". It is never split mid-word. */
internal enum class NameFit { AT_SIZE, SHRUNK, ELLIPSIS }

/** A rough glyph width in em for the app's text faces; real text shrinks with TextAutoSize, this decides the layout around it. */
private const val EM_PER_CHAR = 0.62f

/** [chars] of name in [roomDp] at [startSp] (the style's size) and [floorSp], both times the text scale. */
internal fun nameFit(chars: Int, roomDp: Float, startSp: Float, floorSp: Float, fontScale: Float): NameFit = when {
    chars * EM_PER_CHAR * startSp * fontScale <= roomDp -> NameFit.AT_SIZE
    chars * EM_PER_CHAR * floorSp * fontScale <= roomDp -> NameFit.SHRUNK
    else -> NameFit.ELLIPSIS
}

/** The move row's fixed parts beside the name: tile 32, gaps 12 + 8 + 12, type mark 16, three 36dp numbers with 4dp gaps (about 196dp). */
private val MOVE_ROW_FIXED = 196.dp
/** The same floor [keepBesideMove] uses: below it a name is squeezed to a letter a line. */
private val MOVE_NAME_FLOOR = 72.dp

/** True when the name would get less than its floor beside the numbers: they go on a second line under it. [rowWidth] excludes the details button. */
internal fun moveRowStacked(rowWidth: Dp, fontScale: Float): Boolean = rowWidth - MOVE_ROW_FIXED < MOVE_NAME_FLOOR * fontScale

/** The name's room in a move row of [rowWidth]: beside the numbers, or (stacked) the whole row less tile, gaps and type mark. */
internal fun moveNameRoom(rowWidth: Dp, stacked: Boolean): Dp = if (stacked) rowWidth - (32 + 12 + 8 + 16).dp else rowWidth - MOVE_ROW_FIXED

/**
 * The editor's four move rows stack together when the width rule says so or when one of [names] would end in "…" beside
 * the numbers even at [floorSp] (a long one-word name such as "Flamethrower" at 360 dp x 1.3).
 */
internal fun moveListStacked(rowWidth: Dp, fontScale: Float, names: List<String>, startSp: Float, floorSp: Float): Boolean =
    moveRowStacked(rowWidth, fontScale) ||
        names.any { nameFit(it.length, moveNameRoom(rowWidth, stacked = false).value, startSp, floorSp, fontScale) == NameFit.ELLIPSIS }

/** One number column of a move row: 36dp and its 4dp gap. */
private const val MOVE_COLUMN_DP = 40

/**
 * How many of the BP / Acc / PP columns the editor's one-line move rows keep (B25): all three while every one of [names] fits at
 * least at [floorSp]; else PP goes, then accuracy, so a name is cut with "…" only when power alone still leaves it too little room.
 * The rows never stack: name, type and numbers stay on one line, under heads that line up.
 */
internal fun moveColumns(rowWidth: Dp, fontScale: Float, names: List<String>, startSp: Float, floorSp: Float): Int {
    for (columns in 3 downTo 1) {
        val room = moveNameRoom(rowWidth, stacked = false).value + (3 - columns) * MOVE_COLUMN_DP
        if (names.none { nameFit(it.length, room, startSp, floorSp, fontScale) == NameFit.ELLIPSIS }) return columns
    }
    return 1
}

/** The compact editor header's name: whether the sprite stays, and how the name sits. */
internal data class CompactName(val sprite: Boolean, val fit: NameFit)

/**
 * The compact header row is [rowDp] wide with [targets] 48dp buttons. The 32dp sprite stays unless the name only fits without it;
 * a name that fits in neither way ends in "…" at the floor size.
 */
internal fun compactName(chars: Int, rowDp: Float, targets: Int, startSp: Float, floorSp: Float, fontScale: Float): CompactName {
    fun room(sprite: Boolean) = rowDp - targets * 48 - (targets + if (sprite) 1 else 0) * 8 - if (sprite) 32 else 0
    val with = nameFit(chars, room(true), startSp, floorSp, fontScale)
    if (with != NameFit.ELLIPSIS) return CompactName(true, with)
    return CompactName(false, nameFit(chars, room(false), startSp, floorSp, fontScale))
}
