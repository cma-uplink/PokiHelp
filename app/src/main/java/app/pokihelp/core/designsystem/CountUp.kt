package app.pokihelp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.math.roundToInt

/** Counts up from 0 on first show, then glides between results ([durationMs], by default the Motion glide). Static in previews. */
@Composable
internal fun countUp(target: Double, durationMs: Int = Motion.glideMs): Double {
    val reduced = rememberReducedMotion()
    if (LocalInspectionMode.current || reduced) return target
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) { anim.animateTo(target.toFloat(), tween(durationMs, easing = Motion.emphasizedDecelerate)) }
    // Once settled, show the exact Double so the text matches the screen-reader label.
    return if (anim.value == target.toFloat()) target else anim.value.toDouble()
}

/** [countUp] for whole numbers (a team's score out of 100): the Calc % and the grades count the same way. */
@Composable
internal fun countUp(target: Int, durationMs: Int = Motion.glideMs): Int = countUp(target.toDouble(), durationMs).roundToInt()
