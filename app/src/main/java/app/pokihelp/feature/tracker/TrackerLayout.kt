package app.pokihelp.feature.tracker

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.trackerCue

// Sizes and fit rules of the tracker's screens. Pure, so TrackerLayoutTest can check them with the real fonts.

/** How far a card's slab reaches below it. It is drawn, not laid out, so the gap under a card adds it to keep [Rhythm.block] clear. */
private val CARD_SLAB = 8.dp
/** Down from one card to the next, with [Rhythm.block] of clear space. */
internal val BLOCK_GAP = Rhythm.block + CARD_SLAB
/** A matchup cell's two sprites and the gap between them. */
internal val PAIR_SPRITE = 32.dp
internal val PAIR_GAP = 2.dp
/** The small gap inside a cell or tile. */
internal val CELL_GAP = 6.dp
/** Between two matchup cells: the 1dp line and its room on each side. */
internal val CELL_BETWEEN = CELL_GAP * 2 + PixelLines.outline
/** What the KO badge adds around its text: 6dp padding each side, and with its icon also the 16dp icon and a 4dp gap. */
internal fun koChrome(icon: Boolean) = if (icon) 32.dp else 12.dp
internal val METER_HEIGHT = 8.dp
internal val ITEM_ICON = 24.dp
/** The Bring / Lead columns: a 48dp target, the same width in both preview cards so they line up. */
internal val PICK_COLUMN = 48.dp
internal val LOG_TILE_HEIGHT = 56.dp
internal val LOG_GAP = 2.dp
internal val LOG_PAD = 8.dp
internal val LOG_PAD_NARROW = 4.dp
internal val LOG_PAD_V = 6.dp
/** The tile's border and 2dp of air, both sides: with less, a label that just fits ("Switch" at large text) looks cut off. */
internal val LOG_TILE_INSET = 6.dp
internal val LOG_LABEL_SP = listOf(13f, 12f)
/** The gold Next button's least width. */
internal val NEXT_MIN = 96.dp

/** Next's width for a label [labelDp] wide: a 20dp icon, a 6dp gap and 12dp padding each side. */
internal fun nextButtonDp(labelDp: Float): Float = maxOf(NEXT_MIN.value, labelDp + 50f)

/** One log action, in the order shown; Next is the gold button beside the tiles, never a tile. [short] is drawn when [label] doesn't fit; TalkBack always hears [label]. */
enum class LogAction(val label: String, val short: String = label) {
    MOVE("Move"), SWITCH("Switch", "Swap"), ITEM("Item"), ABILITY("Ability"), FAINTED("Fainted"), NEXT("Next turn", "Next"), UNDO("Undo")
}

internal const val MORE = "More"

/** Who keeps a tile when not all fit, most needed first; Ability goes behind "More" first. */
private val KEEP = listOf(LogAction.MOVE, LogAction.SWITCH, LogAction.UNDO, LogAction.ITEM, LogAction.FAINTED, LogAction.ABILITY)

/** [shown] tiles plus a "More" tile when [more] isn't empty. [shortened]: tiles that draw their short label. [style]: index of the label size. */
data class LogBarFit(val shown: List<LogAction>, val shortened: Set<LogAction>, val style: Int) {
    val more: List<LogAction> get() = LogAction.entries - shown.toSet() - LogAction.NEXT
    val tiles: Int get() = shown.size + if (more.isEmpty()) 0 else 1
    /** Tiles left to right, null = "More": before Undo, which stays at the end. */
    val order: List<LogAction?> get() = shown.filter { it != LogAction.UNDO } + (if (more.isEmpty()) emptyList() else listOf(null)) + shown.filter { it == LogAction.UNDO }
    fun label(a: LogAction) = if (a in shortened) a.short else a.label
}

/**
 * The most equal tiles that fit the room beside the Next button ([nextPx] wide) in one row of [barPx], with every label whole on one
 * line, each at least [minTilePx] wide: all six, else fewer plus "More". Only the labels that don't fit take their short word, so "Next" never turns "Switch" into "Swap"; of
 * the sizes that fit, the one with the fewest short words wins, then the bigger one. [labelPx]: a label's width at a label
 * size. Any unit, as long as it is the same one.
 */
internal fun logBarFit(barPx: Float, gapPx: Float, minTilePx: Float, insetPx: Float, styles: Int, nextPx: Float, labelPx: (String, Int) -> Float): LogBarFit {
    val room = barPx - nextPx - gapPx
    for (tiles in KEEP.size downTo 3) {
        val shown = if (tiles == KEEP.size) KEEP.sorted() else KEEP.take(tiles - 1).sorted()
        val tilePx = (room - gapPx * (tiles - 1)) / tiles
        if (tilePx < minTilePx) continue
        fun fits(text: String, style: Int) = labelPx(text, style) + insetPx <= tilePx
        val best = (0 until styles).mapNotNull { style ->
            val fit = LogBarFit(shown, shown.filterTo(HashSet()) { !fits(it.label, style) }, style)
            val labels = shown.map(fit::label) + if (fit.more.isEmpty()) emptyList() else listOf(MORE)
            fit.takeIf { labels.all { fits(it, style) } }
        }.minByOrNull { it.shortened.size } // the first of equals: the bigger size
        if (best != null) return best
    }
    return LogBarFit(KEEP.take(3).sorted(), KEEP.toSet(), styles - 1)
}

/** A best-of-1 match just saved: its [result] belongs to the fresh session [sessionId] that set up starts over with. */
data class SavedResult(val sessionId: String, val result: MatchResult)

/**
 * The header spot's mood: scouting in team preview, then the saved game's result. A best-of-1 game goes back to set up once saved,
 * so there [lastSaved] is the result, but only in the fresh session it was saved into: any other session has moved on.
 */
internal fun trackerSpotCue(stage: TrackerStage, sessionId: String, gameResult: MatchResult?, lastSaved: SavedResult?): MascotCue =
    if (stage == TrackerStage.PREVIEW) MascotCue(BittoPose.Searching, null) // no line: a bubble would push the lead picker under the finger
    else trackerCue(false, gameResult ?: lastSaved?.takeIf { stage == TrackerStage.SETUP && it.sessionId == sessionId }?.result)

enum class TrackerHeader { NONE, MESSAGE, MASCOT }

/**
 * What tops the tracker: the mascot row (with any message beside it) once the battle is [read], except in a live battle where the
 * turn log needs the room ([saved]: the game has its result), and only when the spot [spotFits]; else the message alone, or nothing,
 * so no empty row adds a gap.
 */
internal fun trackerHeader(stage: TrackerStage, saved: Boolean, read: Boolean, spotFits: Boolean, message: Boolean): TrackerHeader = when {
    read && spotFits && (stage != TrackerStage.BATTLE || saved) -> TrackerHeader.MASCOT
    message -> TrackerHeader.MESSAGE
    else -> TrackerHeader.NONE
}

/** Width of one of [columns] equal cells in [contentPx]. */
internal fun cellPx(contentPx: Float, columns: Int, gapPx: Float): Float = (contentPx - gapPx * (columns - 1)) / columns

/** Narrower than this per unit of font scale, the battle is lists (a row per Pokémon, a table of matchups) instead of tiles. */
private val TILES_FROM = 360.dp

/** Small phones, and large text on any phone: two tiles side by side would wrap every line there. */
internal fun battleAsList(content: Dp, fontScale: Float): Boolean = content < TILES_FROM * fontScale

/** More than two tiles or matchups share a row only when each gets this much (tablets). 154 = the old 150 plus the 4dp the card padding grew by, so a tile keeps its width. */
private val WIDE_CELL = 154.dp

/** Tiles or matchups per row, of [count]: all of them on a tablet, else two. */
internal fun tileColumns(content: Dp, count: Int, gap: Dp, fontScale: Float): Int =
    if (cellPx(content.value, count, gap.value) >= WIDE_CELL.value * fontScale) count else minOf(2, count)

/** How every row of the Pokémon list draws its name: sprite size in dp, index of the text style, or ([above]) on a line of its own over the row. */
internal data class RowFit(val spriteDp: Int, val style: Int, val above: Boolean = false)

/** The biggest sprite, then the biggest style, whose widest word ([wordDp], per style) fits a row with [roomDp] for both and [gapDp] between. */
internal fun rowFit(roomDp: Float, gapDp: Float, wordDp: List<Float>): RowFit {
    for (sprite in listOf(40, 32)) wordDp.forEachIndexed { i, w -> if (sprite + gapDp + w <= roomDp) return RowFit(sprite, i) }
    return RowFit(40, 0, above = true)
}

/** Width of each of the two damage columns of the matchup table in [contentDp], after the sprite pair. */
internal fun tableColumn(contentDp: Float): Float = (contentDp - (PAIR_SPRITE * 2 + PAIR_GAP + CELL_GAP * 2).value) / 2
