package app.pokihelp.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Stepped idle bob (spec §5): flips between up and down every [PokiMotion.bobFrameMs] while [enabled]; stays down
 * otherwise. Read it inside graphicsLayer/draw lambdas so a flip only redraws.
 */
@Composable
fun rememberBobUp(enabled: Boolean): State<Boolean> {
    val up = remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        up.value = false
        while (enabled) {
            delay(PokiMotion.bobFrameMs.toLong())
            up.value = !up.value
        }
    }
    return up
}

/** Gap before Bitto's next blink: 2.5 to 5 seconds (spec §5). */
fun blinkGapMs(random: Random): Long = random.nextLong(PokiMotion.blinkGapMinMs.toLong(), PokiMotion.blinkGapMaxMs + 1L)

/**
 * Bottom row of a sprite's ground shadow in a box [boxPx] wide, as (left, width) in whole px: 60% of the box, centred,
 * [narrowPx] narrower while the sprite is up.
 */
fun groundShadowSpan(boxPx: Float, narrowPx: Float, up: Boolean): Pair<Float, Float> {
    val w = (boxPx * 0.6f).roundToInt() - if (up) narrowPx.roundToInt() else 0
    return ((boxPx - w) / 2f).roundToInt().toFloat() to w.toFloat()
}
