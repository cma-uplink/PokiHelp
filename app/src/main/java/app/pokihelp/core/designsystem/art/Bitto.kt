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

/** Mascot poses. The ones with an open eye blink. Each loops through [frames] drawn frames; frame 0 is the still pose. */
enum class BittoPose(val blinks: Boolean = false, val frames: Int) {
    Idle(blinks = true, frames = 4), Happy(frames = 3), Thinking(blinks = true, frames = 2), Sleeping(frames = 2), Error(frames = 2),
    Celebrating(frames = 4), Searching(blinks = true, frames = 4), NoResults(frames = 3), Offline(frames = 2), NoTeams(frames = 2),
    Wave(frames = 4), Surprised(frames = 2), Proud(frames = 3), Worried(frames = 2), Cheering(frames = 4), Confused(frames = 3), Yawn(frames = 3),
    Determined(frames = 3), Walking(frames = 4),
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

    /** Frame 0 keeps the key it had before the loops, so the still poses resolve as they always did. */
    internal fun key(pose: BittoPose, size: Int, shut: Boolean, frame: Int = 0): String =
        pose.name + (if (shut) "Shut" else "") + size + (if (frame > 0) "f$frame" else "")

    /** ARGB pixels of loop [frame], row by row; 0 is clear. [dark] swaps the outer ink line for the light rim. */
    internal fun pixels(pose: BittoPose, size: Int, shut: Boolean = false, dark: Boolean = false, frame: Int = 0): IntArray {
        val packed = Base64.getDecoder().decode(BittoFrames.data.getValue(key(pose, size, shut, frame)))
        val colours = InflaterInputStream(packed.inputStream()).use { it.readBytes() }
        return IntArray(colours.size) { BittoFrames.palette[colours[it].toInt()].let { c -> if (dark && c == INK) RIM else c } }
    }

    internal fun bitmap(pose: BittoPose, size: Int, shut: Boolean, dark: Boolean, frame: Int = 0): ImageBitmap = bitmaps.getOrPut(key(pose, size, shut, frame) + if (dark) "Dark" else "") {
        android.graphics.Bitmap.createBitmap(pixels(pose, size, shut, dark, frame), size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** The size that fills a [targetDp] box best: the full one wherever it comes out at least as big. */
    internal fun sizeFor(targetDp: Float, density: Float): Int = if (PixelArt.useHd(SMALL, FULL, targetDp, density, nearest = false)) FULL else SMALL
}

/**
 * The mascot centred in a [targetDp] box at the largest whole-number scale that fits; a box with fewer pixels than the small frame (24dp
 * below 2x density) gets it shrunk to the box. [shut] closes the eyes of a pose that [BittoPose.blinks]. [frame] picks the step of
 * the pose's loop, wrapping past [BittoPose.frames]; a blink shows the still pose with its eyes shut. Decorative: the text beside it
 * says what it means.
 */
@Composable
fun BittoImage(pose: BittoPose, targetDp: Dp, modifier: Modifier = Modifier, shut: Boolean = false, frame: Int = 0) {
    val density = LocalDensity.current
    val size = Bitto.sizeFor(targetDp.value, density.density)
    val drawn = with(density) { PixelArt.drawnPx(size, targetDp.value, density.density, nearest = false).toDp() }
    val closed = shut && pose.blinks
    val step = if (closed) 0 else frame.mod(pose.frames) // only the still pose has a blink frame
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val bitmap = remember(pose, size, closed, dark, step) { Bitto.bitmap(pose, size, closed, dark, step) }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(bitmap, contentDescription = null, Modifier.requiredSize(minOf(drawn, targetDp)), filterQuality = if (drawn > targetDp) FilterQuality.Medium else FilterQuality.None)
    }
}
