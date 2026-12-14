package app.pokihelp.feature.teams.share

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelArt.shape
import app.pokihelp.core.designsystem.art.PixelIcons
import kotlin.math.abs

/** 16-grid utility glyphs for sharing, single colour with 2-art-px strokes like [PixelIcons]. */
object ShareIcons {
    /** Three finder squares and four data dots. */
    val qr: ImageVector by lazy {
        fun finder(x: Int, y: Int, ox: Int, oy: Int) = x - ox in 0..4 && y - oy in 0..4 && (x - ox in setOf(0, 4) || y - oy in setOf(0, 4))
        PixelArt.icon("qr", PixelIcons.bold(shape(13, 13) { x, y ->
            finder(x, y, 0, 0) || finder(x, y, 8, 0) || finder(x, y, 0, 8) || (x in setOf(8, 11) && y in setOf(8, 11))
        }))
    }

    /** A framed picture: a mountain and a sun. */
    val image: ImageVector by lazy {
        PixelArt.icon("image", PixelIcons.bold(shape(13, 11) { x, y ->
            x == 0 || x == 12 || y == 0 || y == 10 || (x in 1..9 && y >= 5 + abs(x - 5)) || (x == 9 && y == 3)
        }))
    }
}
