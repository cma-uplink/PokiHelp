package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.components.firstFitting

/** Display-only: "Mega Charizard Y" wraps before "Charizard", so the last letter never stands alone. */
internal fun glueShortTail(name: String): String {
    val i = name.lastIndexOf(' ')
    return if (i > 0 && name.length - i <= 2) name.replaceRange(i, i + 1, "\u00A0") else name
}

/** The first of [shorts] (longest first) whose width fits [roomPx], else the shortest, which then ends in an ellipsis. */
internal fun pickSource(shorts: List<String>, widthsPx: List<Int>, roomPx: Int): String = shorts.getOrElse(firstFitting(widthsPx, roomPx)) { shorts.last() }
