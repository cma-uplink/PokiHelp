package app.pokihelp.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlin.random.Random

/** True while this screen is at least STARTED: idle loops stop when the app goes to the background or the screen is covered. */
@Composable
internal fun isLifecycleStarted(): Boolean {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return state.isAtLeast(Lifecycle.State.STARTED)
}

/**
 * Stepped idle bob (spec §5): flips between up and down every [PokiMotion.bobFrameMs] while [enabled] and the screen
 * is started; stays down otherwise. Read it inside graphicsLayer/draw lambdas so a flip only redraws.
 */
@Composable
fun rememberBobUp(enabled: Boolean): State<Boolean> {
    val up = remember { mutableStateOf(false) }
    val run = enabled && isLifecycleStarted()
    LaunchedEffect(run) {
        up.value = false
        while (run) {
            delay(PokiMotion.bobFrameMs.toLong())
            up.value = !up.value
        }
    }
    return up
}

/** Gap before Bitto's next blink: 2.5 to 5 seconds (spec §5). */
fun blinkGapMs(random: Random): Long = random.nextLong(PokiMotion.blinkGapMinMs.toLong(), PokiMotion.blinkGapMaxMs + 1L)
