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
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap

/** Mascot poses. Each loops through [frames] drawn frames; frame 0 is the still pose. */
enum class BittoPose(val frames: Int) {
    Idle(4), Happy(3), Thinking(2), Sleeping(2), Error(2), Celebrating(4), Searching(4), NoResults(3), Offline(2), NoTeams(2),
    Wave(4), Surprised(2), Proud(3), Worried(2), Cheering(4), Confused(3), Yawn(3), Determined(3), Walking(4),
}

/**
 * The mascot, Jushi ([JushiSprite]), as pixels: one 32 x 32 grid per pose and loop frame ([JushiFrames]), drawn at whole scales
 * only. (The type keeps the mascot's first code name so the screens that show it did not change.)
 */
object Bitto {
    internal const val GRID = JushiSprite.SIZE

    /** The outline: ink on light pages, charcoal on dark pages. */
    internal const val INK = JushiSprite.INK
    internal const val RIM = JushiSprite.INK_DARK

    private val bitmaps = ConcurrentHashMap<String, ImageBitmap>()

    /** ARGB pixels of [pose]'s loop [frame], row by row; 0 is clear. [dark] swaps the outline for charcoal. */
    internal fun pixels(pose: BittoPose, frame: Int = 0, dark: Boolean = false): IntArray {
        val rows = JushiFrames.frame(pose, frame)
        return IntArray(GRID * GRID) { i ->
            val c = rows[i / GRID][i % GRID]
            if (c == '.') 0 else if (dark && c == 'o') RIM else JushiSprite.palette.getValue(c)
        }
    }

    internal fun bitmap(pose: BittoPose, frame: Int, dark: Boolean): ImageBitmap =
        bitmaps.getOrPut(pose.name + frame.mod(pose.frames) + if (dark) "Dark" else "") {
            android.graphics.Bitmap.createBitmap(pixels(pose, frame, dark), GRID, GRID, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
        }
}

/** How far the mascot may stand over its box, both sides together. */
private const val OVERHANG_DP = 0.99f

/**
 * The mascot centred in a [targetDp] box at the largest whole-number scale that fits: 3x (96 px) in the 48dp corner spot and 6x
 * (192 px) in a 74dp empty state on a 420dpi phone. A scale that stands over the box by less than 1dp still counts as fitting. The
 * pixels stay whole, so at some densities it is smaller than the box (64dp of 74 at exactly 2x). A box with fewer pixels than the grid gets it shrunk to the box. [frame] picks
 * the step of the pose's loop, wrapping past [BittoPose.frames]. Decorative: the text beside it says what it means.
 */
@Composable
fun BittoImage(pose: BittoPose, targetDp: Dp, modifier: Modifier = Modifier, frame: Int = 0) {
    val density = LocalDensity.current
    val drawn = with(density) { PixelArt.drawnPx(Bitto.GRID, targetDp.value + OVERHANG_DP, density.density, nearest = false).toDp() }
    val step = frame.mod(pose.frames)
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val bitmap = remember(pose, dark, step) { Bitto.bitmap(pose, step, dark) }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(bitmap, contentDescription = null, Modifier.requiredSize(if (drawn > targetDp + OVERHANG_DP.dp) targetDp else drawn), filterQuality = if (drawn > targetDp + OVERHANG_DP.dp) FilterQuality.Medium else FilterQuality.None)
    }
}
