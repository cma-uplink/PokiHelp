package app.pokihelp.feature.meta

/** The six team sprites' size and gap in dp, and whether they wrap to a second line when even the small ones do not fit. */
internal data class TourSprites(val size: Int, val gap: Int, val wrap: Boolean)

/** What a library row's sprites get in a row [rowDp] wide: less the options glyph (24dp) and its 8dp gap. The text sits above them. */
internal fun tourSpriteRoom(rowDp: Float): Float = rowDp - 32

/** 34dp sprites (6 x 34 + 5 x 5 = 229dp), then 28dp (6 x 28 + 5 x 3 = 183dp), then 28dp wrapped (Q98). */
internal fun tourSprites(roomDp: Float): TourSprites = when {
    roomDp >= 229 -> TourSprites(34, 5, false)
    roomDp >= 183 -> TourSprites(28, 3, false)
    else -> TourSprites(28, 3, true)
}
