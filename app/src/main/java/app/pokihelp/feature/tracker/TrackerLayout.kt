package app.pokihelp.feature.tracker

import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelLines

// Sizes and fit rules of the tracker's screens. Pure, so TrackerLayoutTest can check them with the real fonts.

/** Gap between two tiles or cards: the card's slab (up to 8dp) is drawn inside it. */
internal val GRID_GAP = 10.dp
/** A matchup cell's two sprites and the gap between them. */
internal val PAIR_SPRITE = 32.dp
internal val PAIR_GAP = 2.dp
/** The small gap inside a cell or tile. */
internal val CELL_GAP = 6.dp
/** Between two matchup cells: the 1dp line and its room on each side. */
internal val CELL_BETWEEN = CELL_GAP * 2 + PixelLines.outline
/** What KoVerdictBadge (compact) adds around its text: the 16dp icon, a 6dp gap and 6dp padding each side. */
internal val KO_CHROME = 34.dp
internal val METER_HEIGHT = 8.dp
internal val ITEM_ICON = 24.dp
/** The Bring / Lead columns: a 48dp target, the same width in both preview cards so they line up. */
internal val PICK_COLUMN = 48.dp
internal val LOG_TILE_HEIGHT = 56.dp
internal val LOG_GAP = 4.dp
internal val LOG_PAD = 8.dp
internal val LOG_PAD_NARROW = 4.dp
internal val LOG_PAD_V = 6.dp
/** The tile's border and 1dp of air, both sides. */
internal val LOG_TILE_INSET = 4.dp
internal val LOG_LABEL_SP = listOf(13f, 12f)

/** One log tile, in the order shown. [short] is drawn when [label] doesn't fit; TalkBack always hears [label]. */
enum class LogAction(val label: String, val short: String = label) {
    MOVE("Move"), SWITCH("Switch"), ITEM("Item"), ABILITY("Ability"), FAINTED("Fainted"), NEXT("Next turn", "Next"), UNDO("Undo")
}

internal const val MORE = "More"

/** Who keeps a tile when not all fit, most needed first; Ability goes behind "More" first. */
private val KEEP = listOf(LogAction.MOVE, LogAction.SWITCH, LogAction.NEXT, LogAction.UNDO, LogAction.ITEM, LogAction.FAINTED, LogAction.ABILITY)

/** [shown] tiles plus a "More" tile when [more] isn't empty. [style]: index of the label size. */
data class LogBarFit(val shown: List<LogAction>, val short: Boolean, val style: Int) {
    val more: List<LogAction> get() = LogAction.entries - shown.toSet()
    val tiles: Int get() = shown.size + if (more.isEmpty()) 0 else 1
    /** Tiles left to right, null = "More": before Next and Undo, which stay at the end. */
    val order: List<LogAction?> get() = shown.filter { it < LogAction.NEXT } + (if (more.isEmpty()) emptyList() else listOf(null)) + shown.filter { it >= LogAction.NEXT }
    fun label(a: LogAction) = if (short) a.short else a.label
}

/**
 * The most equal tiles that fit one row of [barPx] with every label whole on one line, each at least [minTilePx] wide: all seven,
 * else fewer plus "More". [labelPx]: a label's width at a label size. Any unit, as long as it is the same one.
 */
internal fun logBarFit(barPx: Float, gapPx: Float, minTilePx: Float, insetPx: Float, styles: Int, labelPx: (String, Int) -> Float): LogBarFit {
    for (tiles in LogAction.entries.size downTo 3) {
        val shown = if (tiles == LogAction.entries.size) LogAction.entries.toList() else KEEP.take(tiles - 1).sorted()
        val tilePx = (barPx - gapPx * (tiles - 1)) / tiles
        if (tilePx < minTilePx) continue
        for (short in listOf(false, true)) for (style in 0 until styles) {
            val fit = LogBarFit(shown, short, style)
            val labels = shown.map(fit::label) + if (fit.more.isEmpty()) emptyList() else listOf(MORE)
            if (labels.all { labelPx(it, style) + insetPx <= tilePx }) return fit
        }
    }
    return LogBarFit(KEEP.take(2).sorted(), true, styles - 1)
}

/** Width of one of [columns] equal cells in [contentPx]. */
internal fun cellPx(contentPx: Float, columns: Int, gapPx: Float): Float = (contentPx - gapPx * (columns - 1)) / columns

/** More than two tiles or matchups share a row only when each gets this much (tablets). */
internal val WIDE_CELL = 150.dp

/** The most columns, of all [count], two or one, whose cells [hold] everything; more than two also need [widePx] each. */
private fun columns(contentPx: Float, count: Int, gapPx: Float, widePx: Float, hold: (Float) -> Boolean): Int =
    listOf(count, 2, 1).first { c -> c <= count && (c == 1 || cellPx(contentPx, c, gapPx).let { (c == 2 || it >= widePx) && hold(it) }) }

/** How the tiles of the Pokémon out are laid out, the same for all: the name beside the sprite or under it, the item beside its picture or under it. */
internal data class TileFit(val columns: Int, val nameBeside: Boolean, val itemBeside: Boolean)

/** [padPx]: both side paddings. [spritePx], [iconPx]: with their gap. [namePx], [itemPx]: the widest word of any name and any item line. */
internal fun tileFit(
    contentPx: Float, count: Int, gapPx: Float, widePx: Float, padPx: Float, spritePx: Float, iconPx: Float, namePx: Float, itemPx: Float,
): TileFit {
    val n = columns(contentPx, count, gapPx, widePx) { maxOf(namePx, itemPx) + padPx <= it }
    val inner = cellPx(contentPx, n, gapPx) - padPx
    return TileFit(n, spritePx + namePx <= inner, iconPx + itemPx <= inner)
}

/** How the matchup cells are laid out, the same for all: who moves first beside the two sprites, the KO badge beside the range; else below. */
internal data class MatchupFit(val columns: Int, val firstBeside: Boolean, val badgeBeside: Boolean)

/** [gapPx]: between cells; [innerPx]: inside one. [firstPx], [movePx]: the widest word of the speed text and of any move. [rangePx], [badgePx]: the widest of each. */
internal fun matchupFit(
    contentPx: Float, count: Int, gapPx: Float, widePx: Float, innerPx: Float, spritesPx: Float,
    firstPx: Float, movePx: Float, rangePx: Float, badgePx: Float,
): MatchupFit {
    val n = columns(contentPx, count, gapPx, widePx) { maxOf(firstPx, movePx, maxOf(rangePx, badgePx)) <= it }
    val cell = cellPx(contentPx, n, gapPx)
    return MatchupFit(n, spritesPx + innerPx + firstPx <= cell, rangePx + innerPx + badgePx <= cell)
}
