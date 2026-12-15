package app.pokihelp.feature.speed

import app.pokihelp.core.domain.damage.Weather

/** Fixed parts of a tier table row, in dp: sprite (pro mode: its listSprite token), the gap after it, the gap before the number columns, the row's inner padding. */
internal const val T_SPRITE = 40f
internal const val T_SPRITE_GAP = 8f
internal const val T_NAME_GAP = 8f
internal const val T_COL_GAP = 4f
internal const val T_PAD = 4f

/**
 * What a tier table shows at one width. [valueCols] is how many of the row's benchmarks are columns, counted from the right
 * (Max is always one; 0 SP goes first, then 32 SP); the rest move to TalkBack and the details sheet. [nameDp] is the name block.
 */
internal data class TableSpec(val showRank: Boolean, val valueCols: Int, val nameDp: Float)

/**
 * Picks the columns for a [rowDp]-wide row: all [valueCount] benchmarks and the rank when the name keeps [nameMinDp], else 0 SP
 * goes, then 32 SP, then the rank. [youDp] is the You column's width while something is pinned, 0 otherwise (its room goes to names).
 * Widths come measured from the screen (they follow the font scale).
 */
internal fun tableSpec(rowDp: Float, valueCount: Int, rankDp: Float, colDp: Float, youDp: Float, nameMinDp: Float, spriteDp: Float = T_SPRITE): TableSpec {
    fun room(rank: Boolean, k: Int) = rowDp - 2 * T_PAD - (if (rank) rankDp + T_COL_GAP else 0f) - spriteDp - T_SPRITE_GAP - T_NAME_GAP -
        k * colDp - (k - 1) * T_COL_GAP - (if (youDp > 0f) T_COL_GAP + youDp else 0f)
    for (k in valueCount downTo 1) if (room(true, k) >= nameMinDp) return TableSpec(true, k, room(true, k))
    return TableSpec(false, 1, room(false, 1))
}

/** The Modifiers row's summary: "Rain · Tailwind · Scarf · +1", or "None". The pin's own modifiers only count on Speed. */
internal fun modifierSummary(i: SpeedInputs): String {
    val parts = buildList {
        if (i.weather != Weather.NONE) add(i.weather.name.lowercase().replaceFirstChar { it.uppercase() })
        if (i.teamMode) {
            if (i.myTailwind) add("My Tailwind")
            if (i.tailwind) add("Their Tailwind")
        } else if (i.tailwind) add("Tailwind")
        if (i.trickRoom) add("Trick Room")
        val m = i.pin?.mods
        if (m != null) {
            if (m.scarf) add("Scarf")
            if (m.paralyzed) add("Para")
            if (m.stage != 0) add(if (m.stage > 0) "+${m.stage}" else "${m.stage}")
        }
    }
    return if (parts.isEmpty()) "None" else parts.joinToString(" · ")
}
