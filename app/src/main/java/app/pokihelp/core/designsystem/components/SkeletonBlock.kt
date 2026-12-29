package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.isLifecycleStarted
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round
import kotlinx.coroutines.delay

/** The two-step fade (the design's `.sk`): full, between, 55%, between; one round in 1200 ms, half a second and more on each side. */
internal fun skeletonAlpha(frame: Int): Float = SKELETON_ALPHAS[Math.floorMod(frame, SKELETON_ALPHAS.size)]

private val SKELETON_ALPHAS = floatArrayOf(1f, 0.775f, 0.55f, 0.775f)

/** A skeleton shows only when loading takes this long: what is there at once never flashes grey first. Its room is kept from the start. */
internal const val SKELETON_WAIT_MS = 200L

/** One 4-frame counter for every [SkeletonBlock] under [ProvideSkeletonClock], so all blocks on a screen step in phase (spec §6.3). */
@Stable
class SkeletonClock {
    internal val frame = mutableIntStateOf(0)
    internal var users by mutableIntStateOf(0)
}

/** Null (previews, tests) = each block runs its own frames, as before. */
val LocalSkeletonClock: ProvidableCompositionLocal<SkeletonClock?> = staticCompositionLocalOf { null }

/**
 * App root: the shared skeleton clock. It ticks every [PokiMotion.skeletonFrameMs] only while a block is on screen,
 * motion is on and the app is started.
 */
@Composable
fun ProvideSkeletonClock(content: @Composable () -> Unit) {
    val clock = remember { SkeletonClock() }
    val reduced = rememberReducedMotion()
    if (clock.users > 0 && !reduced && isLifecycleStarted()) LaunchedEffect(clock) {
        while (true) {
            delay(PokiMotion.skeletonFrameMs.toLong())
            clock.frame.intValue = (clock.frame.intValue + 1) % 4
        }
    }
    CompositionLocalProvider(LocalSkeletonClock provides clock, content = content)
}

/**
 * The skeleton's opacity, read in a draw or layer block: [skeletonAlpha] of the shared clock (or its own without one), 1 under
 * reduced motion.
 */
@Composable
internal fun rememberSkeletonAlpha(): () -> Float {
    val reduced = rememberReducedMotion()
    val clock = LocalSkeletonClock.current
    val own = remember { mutableIntStateOf(0) }
    if (clock != null) DisposableEffect(clock) {
        clock.users += 1
        onDispose { clock.users -= 1 }
    } else if (!reduced && isLifecycleStarted()) LaunchedEffect(Unit) { while (true) { delay(PokiMotion.skeletonFrameMs.toLong()); own.intValue = (own.intValue + 1) % 4 } }
    return { if (reduced) 1f else skeletonAlpha(clock?.frame?.intValue ?: own.intValue) }
}

/** False for the first [SKELETON_WAIT_MS] of a skeleton; true at once with [wait] false and in previews. */
@Composable
internal fun skeletonShows(wait: Boolean = true): Boolean {
    val inspection = LocalInspectionMode.current
    var waited by remember { mutableStateOf(inspection || !wait) }
    if (!waited) LaunchedEffect(Unit) { delay(SKELETON_WAIT_MS); waited = true }
    return waited
}

/** Size it with [modifier]. A block in the bar-track colour that fades in two steps, after [SKELETON_WAIT_MS]; still under reduced
 * motion. [wait] false: at once, where the caller has waited already. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = PixelShapes.c4, wait: Boolean = true) {
    val waited = skeletonShows(wait)
    val alpha = rememberSkeletonAlpha()
    Box(modifier.graphicsLayer { this.alpha = if (waited) alpha() else 0f }.clip(shape).background(MaterialTheme.pokiColors.track))
}
