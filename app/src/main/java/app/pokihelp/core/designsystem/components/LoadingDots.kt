package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.isLifecycleStarted
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round
import kotlinx.coroutines.delay

/** One loop of the three dots, and how much later each dot starts than the one before it. */
internal const val DOTS_LOOP_MS = 900
internal const val DOTS_STEP_MS = 150
/** A dot's opacity in the second half of its loop. */
private const val DOT_LOW = 0.3f

/** The opacity of dot [i] at [frame] steps of [DOTS_STEP_MS]: full for the first half of its loop, low for the second; no fade between. */
internal fun dotAlpha(i: Int, frame: Int): Float {
    val t = frame - i
    return if (t < 0 || t % (DOTS_LOOP_MS / DOTS_STEP_MS) < DOTS_LOOP_MS / DOTS_STEP_MS / 2) 1f else DOT_LOW
}

/** Working, in the place of an icon: three 4dp squares 4dp apart in a 20dp wide box, blinking one after the other. Still under reduced motion. */
@Composable
fun LoadingDots(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    val reduced = rememberReducedMotion()
    var frame by remember { mutableIntStateOf(0) }
    if (!reduced && isLifecycleStarted()) LaunchedEffect(Unit) { while (true) { delay(DOTS_STEP_MS.toLong()); frame++ } }
    Canvas(modifier.size(20.dp, 4.dp)) {
        val side = round(4.dp.toPx())
        repeat(3) { i -> drawRect(color, Offset(round(8.dp.toPx() * i), 0f), Size(side, side), alpha = if (reduced) 1f else dotAlpha(i, frame)) }
    }
}
