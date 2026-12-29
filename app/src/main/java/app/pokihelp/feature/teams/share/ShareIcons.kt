package app.pokihelp.feature.teams.share

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelArt.shape
import app.pokihelp.core.designsystem.art.PixelIcons
import kotlin.math.abs

/** 16-grid utility glyphs for sharing and the team menus, single colour with 2-art-px strokes like [PixelIcons]. */
object ShareIcons {
    /** Three finder squares and four data dots. */
    val qr: ImageVector by lazy {
        fun finder(x: Int, y: Int, ox: Int, oy: Int) = x - ox in 0..4 && y - oy in 0..4 && (x - ox in setOf(0, 4) || y - oy in setOf(0, 4))
        PixelArt.icon("qr", PixelIcons.bold(shape(13, 13) { x, y ->
            finder(x, y, 0, 0) || finder(x, y, 8, 0) || finder(x, y, 0, 8) || (x in setOf(8, 11) && y in setOf(8, 11))
        }))
    }

    /** Two squares, one over the other, in the text colour: the team code, beside the coloured copy icon of the Showdown text. */
    val code: ImageVector by lazy {
        PixelArt.icon("code", PixelIcons.bold(shape(12, 12) { x, y ->
            val front = x in 0..7 && y in 4..11
            (front && (x == 0 || x == 7 || y == 4 || y == 11)) || (!front && x in 4..11 && y in 0..7 && (x == 4 || x == 11 || y == 0 || y == 7))
        }))
    }

    /** A framed picture: a mountain and a sun. */
    val image: ImageVector by lazy {
        PixelArt.icon("image", PixelIcons.bold(shape(13, 11) { x, y ->
            x == 0 || x == 12 || y == 0 || y == 10 || (x in 1..9 && y >= 5 + abs(x - 5)) || (x == 9 && y == 3)
        }))
    }

    /** An arrow rising out of a tray. */
    val share: ImageVector by lazy {
        PixelArt.icon("share", PixelIcons.bold(shape(11, 12) { x, y ->
            (x == 5 && y <= 8) || (y == abs(x - 5) && y <= 3) || y == 11 || ((x == 0 || x == 10) && y >= 6)
        }))
    }

    /** Three dots in a row: "more options". */
    val more: ImageVector get() = PixelIcons.more

    /** A folder with a tab. */
    val folder: ImageVector by lazy {
        PixelArt.icon("folder", PixelIcons.bold(shape(13, 10) { x, y ->
            (x == 0) || (y == 0 && x <= 4) || (x == 5 && y == 1) || (y == 2 && x >= 5) || (x == 12 && y >= 2) || y == 9
        }))
    }

    /** A pencil, point at the bottom left. */
    val rename: ImageVector by lazy {
        PixelArt.icon("rename", PixelIcons.bold(shape(12, 12) { x, y -> (x + y in 10..12 && x >= 2) || (x <= 1 && y >= 10) }))
    }
}
