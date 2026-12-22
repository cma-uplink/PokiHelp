package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.InflaterInputStream

/** Mascot poses. The ones with an open eye blink. */
enum class BittoPose(val blinks: Boolean = false, val frames: Int = 1) {
    Idle(blinks = true), Happy, Thinking(blinks = true), Sleeping, Error, Celebrating, Searching(blinks = true), NoResults, Offline, NoTeams,
    Wave, Surprised, Proud, Worried, Cheering, Confused, Yawn, Determined // art and frame counts come in Task 2
}

/**
 * The mascot (Wardeko, the hooded lantern scout) at two sizes: [SMALL], with a sturdier build for small boxes, and [FULL]. It is
 * drawn in code from parts (BittoStances in the test sources). Drawing takes a phone over half a second, so the finished pixels
 * ship in [BittoFrames].
 */
object Bitto {
    internal const val SMALL = 48
    internal const val FULL = 96

    /** The ink line round the outside of every frame, and the light rim it turns to on a dark page so the navy cloak stays readable. */
    internal const val INK = 0xFF160C26.toInt()
    internal const val RIM = 0xFF8A8FC4.toInt()

    private val bitmaps = ConcurrentHashMap<String, ImageBitmap>()

    internal fun key(pose: BittoPose, size: Int, shut: Boolean) = pose.name + (if (shut) "Shut" else "") + size

    /** ARGB pixels, row by row; 0 is clear. [dark] swaps the outer ink line for the light rim. */
    internal fun pixels(pose: BittoPose, size: Int, shut: Boolean = false, dark: Boolean = false): IntArray {
        val packed = Base64.getDecoder().decode(BittoFrames.data.getValue(key(pose, size, shut)))
        val colours = InflaterInputStream(packed.inputStream()).use { it.readBytes() }
        return IntArray(colours.size) { BittoFrames.palette[colours[it].toInt()].let { c -> if (dark && c == INK) RIM else c } }
    }

    internal fun bitmap(pose: BittoPose, size: Int, shut: Boolean, dark: Boolean): ImageBitmap = bitmaps.getOrPut(key(pose, size, shut) + if (dark) "Dark" else "") {
        android.graphics.Bitmap.createBitmap(pixels(pose, size, shut, dark), size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** The size that fills a [targetDp] box best: the full one wherever it comes out at least as big. */
    internal fun sizeFor(targetDp: Float, density: Float): Int = if (PixelArt.useHd(SMALL, FULL, targetDp, density, nearest = false)) FULL else SMALL
}

/**
 * The mascot centred in a [targetDp] box at the largest whole-number scale that fits; a box with fewer pixels than the small frame (24dp
 * below 2x density) gets it shrunk to the box. [shut] closes the eyes of a pose that [BittoPose.blinks]. Decorative: the text
 * beside it says what it means.
 */
@Composable
fun BittoImage(pose: BittoPose, targetDp: Dp, modifier: Modifier = Modifier, shut: Boolean = false) {
    val density = LocalDensity.current
    val size = Bitto.sizeFor(targetDp.value, density.density)
    val drawn = with(density) { PixelArt.drawnPx(size, targetDp.value, density.density, nearest = false).toDp() }
    val closed = shut && pose.blinks
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val bitmap = remember(pose, size, closed, dark) { Bitto.bitmap(pose, size, closed, dark) }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(bitmap, contentDescription = null, Modifier.requiredSize(minOf(drawn, targetDp)), filterQuality = if (drawn > targetDp) FilterQuality.Medium else FilterQuality.None)
    }
}
