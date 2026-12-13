package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.concurrent.ConcurrentHashMap

enum class PedestalSize(val width: Int) { Small(32), Medium(40), Large(36) }

object SpriteSlotArt {
    /** 24x24 egg-shaped placeholder, single colour (tinted by the caller). */
    val silhouette: ImageVector by lazy {
        PixelArt.grid(
            "silhouette",
            PixelArt.shape(24, 24) { x, y ->
                val dx = (x + 0.5 - 12.0) / 8.5
                val dy = (y + 0.5 - 13.0) / 11.0
                dx * dx + dy * dy <= 1.0
            },
            mapOf('#' to Color.Black),
        )
    }

    private val cache = ConcurrentHashMap<List<Any>, ImageVector>()

    /** 3-colour mask, width x 8 px: highlight rim, top face, side. */
    fun pedestal(size: PedestalSize, top: Color, side: Color, highlight: Color): ImageVector =
        cache.getOrPut(listOf(size, top, side, highlight)) {
            val w = size.width
            val rows = listOf(
                'H' to w - 14, 'T' to w - 6, 'T' to w - 2, 'T' to w,
                'S' to w, 'S' to w - 2, 'S' to w - 6, 'S' to w - 14,
            ).map { (c, n) ->
                val pad = (w - n) / 2
                ".".repeat(pad) + c.toString().repeat(n) + ".".repeat(w - n - pad)
            }
            PixelArt.grid("pedestal${size.name}", rows, mapOf('H' to highlight, 'T' to top, 'S' to side))
        }
}
