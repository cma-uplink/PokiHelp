package app.pokihelp.core.designsystem.art

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.ui.platform.LocalContext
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
 * The mascot, Fourteen: a knight whose shield carries the 14 and whose cape, sword and eyes are 1s and 0s, as pixels. tools/mascot/knight.py
 * draws every pose and loop frame and writes one strip of frames per pose to assets/mascot, in two grids: [GRID] for empty states and
 * the simpler [GRID_SMALL] for the corner spot. (The type keeps the mascot's first code name so the screens that show it did not change.)
 */
object Bitto {
    internal const val GRID = 96
    internal const val GRID_SMALL = 64

    /** The outline: ink on light pages, charcoal on dark pages. */
    internal const val INK = 0xFF141519.toInt()
    internal const val RIM = 0xFF3A3C48.toInt()

    private val bitmaps = ConcurrentHashMap<String, List<ImageBitmap>>()

    /** The strip of [pose]'s frames, side by side, each [grid] pixels square. */
    internal fun asset(pose: BittoPose, grid: Int): String = "mascot/${pose.name.lowercase()}_$grid.png"

    /** The grid that stands largest in a [targetDp] box; the finer one when both come out the same. */
    internal fun gridFor(targetDp: Float, density: Float): Int =
        if (PixelArt.useHd(GRID_SMALL, GRID, targetDp, density, nearest = false)) GRID else GRID_SMALL

    /** [px] with the outline for a [dark] page: only the ink changes, to charcoal. */
    internal fun outlined(px: IntArray, dark: Boolean): IntArray = if (dark) IntArray(px.size) { if (px[it] == INK) RIM else px[it] } else px

    /** [pose]'s loop [frame]. The first call for a pose reads its small strip and keeps all of its frames. */
    internal fun bitmap(assets: AssetManager, pose: BittoPose, frame: Int, grid: Int, dark: Boolean): ImageBitmap =
        bitmaps.getOrPut(asset(pose, grid) + dark) {
            val strip = assets.open(asset(pose, grid)).use { checkNotNull(BitmapFactory.decodeStream(it)) }
            List(pose.frames) { f ->
                val px = IntArray(grid * grid).also { strip.getPixels(it, 0, grid, f * grid, 0, grid, grid) }
                Bitmap.createBitmap(outlined(px, dark), grid, grid, Bitmap.Config.ARGB_8888).asImageBitmap()
            }
        }[frame.mod(pose.frames)]
}

/** How far the mascot may stand over its box, both sides together. */
private const val OVERHANG_DP = 0.99f

/**
 * The mascot centred in a [targetDp] box at the largest whole-number scale that fits: the small grid at 2x (128 px) in the 48dp
 * corner spot and the full one at 2x (192 px) in a 74dp empty state on a 420dpi phone. A scale that stands over the box by less than 1dp still counts as fitting. The
 * pixels stay whole, so at some densities it is smaller than the box (64dp of 74 at exactly 2x). A box with fewer pixels than the small grid gets it shrunk to the box. [frame] picks
 * the step of the pose's loop, wrapping past [BittoPose.frames]. Decorative: the text beside it says what it means.
 */
@Composable
fun BittoImage(pose: BittoPose, targetDp: Dp, modifier: Modifier = Modifier, frame: Int = 0) {
    val density = LocalDensity.current
    val assets = LocalContext.current.assets
    val grid = Bitto.gridFor(targetDp.value + OVERHANG_DP, density.density)
    val drawn = with(density) { PixelArt.drawnPx(grid, targetDp.value + OVERHANG_DP, density.density, nearest = false).toDp() }
    val step = frame.mod(pose.frames)
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val bitmap = remember(pose, dark, step, grid) { Bitto.bitmap(assets, pose, step, grid, dark) }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(bitmap, contentDescription = null, Modifier.requiredSize(if (drawn > targetDp + OVERHANG_DP.dp) targetDp else drawn), filterQuality = if (drawn > targetDp + OVERHANG_DP.dp) FilterQuality.Medium else FilterQuality.None)
    }
}
