package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.isLifecycleStarted
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round
import kotlinx.coroutines.delay

/** Left edge, as a fraction of the width, of the lighter band in skeleton frame [frame]: one quarter per frame, wrapping after 4. */
internal fun skeletonBandStart(frame: Int): Float = (frame % 4) / 4f

/** The band is lighter than the block in both themes: at night the container steps get darker, so lift toward onSurface. */
internal fun skeletonBand(block: Color, high: Color, onSurface: Color, dark: Boolean): Color = if (dark) lerp(block, onSurface, 0.12f) else high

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

/** Size it with [modifier]. A surfaceContainerHighest block; a band a quarter wide steps across in 4 frames. Static under reduced motion. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = PixelShapes.c4) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val clock = LocalSkeletonClock.current
    var own by remember { mutableIntStateOf(0) }
    if (clock != null) DisposableEffect(clock) {
        clock.users += 1
        onDispose { clock.users -= 1 }
    } else if (!reduced && isLifecycleStarted()) LaunchedEffect(Unit) { while (true) { delay(PokiMotion.skeletonFrameMs.toLong()); own = (own + 1) % 4 } }
    val band = skeletonBand(c.surfaceContainerHighest, c.surfaceContainerHigh, c.onSurface, dark = c.surface.luminance() < 0.5f)
    Box(
        modifier.clip(shape).background(c.surfaceContainerHighest).drawBehind {
            if (!reduced) {
                val frame = clock?.frame?.intValue ?: own
                drawRect(band, Offset(round(skeletonBandStart(frame) * size.width), 0f), Size(round(size.width / 4f), size.height))
            }
        },
    )
}

@Composable
internal fun SkeletonSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    repeat(2) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(Modifier.size(56.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(Modifier.width(200.dp).height(12.dp), PixelShapes.c2)
                SkeletonBlock(Modifier.width(120.dp).height(20.dp), PixelShapes.c2)
            }
        }
    }
}

@Preview(showBackground = true) @Composable private fun SkeletonLight() = PokiHelpTheme(darkTheme = false) { Surface { SkeletonSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SkeletonDark() = PokiHelpTheme(darkTheme = true) { Surface { SkeletonSamples() } }
