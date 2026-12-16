package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.InflaterInputStream

/** Mascot poses. The ones with an open eye blink. */
enum class BittoPose(val blinks: Boolean = false) {
    Idle(blinks = true), Happy, Thinking(blinks = true), Sleeping, Error, Celebrating, Searching(blinks = true), NoResults, Offline, NoTeams
}

/**
 * Bitto, the app's robot, at two sizes: [SMALL], with a sturdier build for small boxes, and [FULL]. He is drawn in code from parts
 * (BittoStances in the test sources). Drawing takes a phone over half a second, so the finished pixels ship in [BittoFrames].
 */
object Bitto {
    internal const val SMALL = 48
    internal const val FULL = 96

    private val bitmaps = ConcurrentHashMap<String, ImageBitmap>()

    internal fun key(pose: BittoPose, size: Int, shut: Boolean) = pose.name + (if (shut) "Shut" else "") + size

    /** ARGB pixels, row by row; 0 is clear. */
    internal fun pixels(pose: BittoPose, size: Int, shut: Boolean = false): IntArray {
        val packed = Base64.getDecoder().decode(BittoFrames.data.getValue(key(pose, size, shut)))
        val colours = InflaterInputStream(packed.inputStream()).use { it.readBytes() }
        return IntArray(colours.size) { BittoFrames.palette[colours[it].toInt()] }
    }

    internal fun bitmap(pose: BittoPose, size: Int, shut: Boolean): ImageBitmap = bitmaps.getOrPut(key(pose, size, shut)) {
        android.graphics.Bitmap.createBitmap(pixels(pose, size, shut), size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** The size that fills a [targetDp] box best: the full one wherever it comes out at least as big. */
    internal fun sizeFor(targetDp: Float, density: Float): Int = if (PixelArt.useHd(SMALL, FULL, targetDp, density, nearest = false)) FULL else SMALL
}

/**
 * Bitto centred in a [targetDp] box at the largest whole-number scale that fits; a box with fewer pixels than the small frame (24dp
 * below 2x density) gets it shrunk to the box. [shut] closes the eyes of a pose that [BittoPose.blinks]. Decorative: the text
 * beside him says what he means.
 */
@Composable
fun BittoImage(pose: BittoPose, targetDp: Dp, modifier: Modifier = Modifier, shut: Boolean = false) {
    val density = LocalDensity.current
    val size = Bitto.sizeFor(targetDp.value, density.density)
    val drawn = with(density) { PixelArt.drawnPx(size, targetDp.value, density.density, nearest = false).toDp() }
    val closed = shut && pose.blinks
    val bitmap = remember(pose, size, closed) { Bitto.bitmap(pose, size, closed) }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(bitmap, contentDescription = null, Modifier.requiredSize(minOf(drawn, targetDp)), filterQuality = if (drawn > targetDp) FilterQuality.Medium else FilterQuality.None)
    }
}
