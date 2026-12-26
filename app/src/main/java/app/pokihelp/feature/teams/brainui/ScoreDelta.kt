package app.pokihelp.feature.teams.brainui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import app.pokihelp.core.designsystem.components.DeltaText
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.abs

/** The grade's score moves from the old value to a new one over this long after a change (Apply, Fit team, Fit whole team, Undo). */
const val SCORE_CHANGE_MS = 600

/** The arrow beside a changed score stays this long after the count, fading out. */
private const val DELTA_FADE_MS = 1400

/** The change from [old] to [new] worth an arrow: null on first show, or when it rounds to nothing (one decimal). */
internal fun scoreDelta(old: Double?, new: Double?): Double? =
    if (old == null || new == null || abs(new - old) < 0.05) null else new - old

/**
 * Beside the grade's score: after it changes, the change ("▲ +3.2" in green, "▼ −1.0" in red) while the score counts to its new
 * value, then fading out. Never on first show. With reduced motion (or in a preview) nothing shows: the score jumps, nothing moves.
 * Spoken as "up 3.2 points" when it shows.
 */
@Composable
fun ScoreDelta(score: Double?, modifier: Modifier = Modifier) {
    if (rememberReducedMotion() || LocalInspectionMode.current) return
    var last by remember { mutableStateOf(score) }
    var delta by remember { mutableStateOf<Double?>(null) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(score) {
        val d = scoreDelta(last, score)
        if (score != null) last = score
        if (d == null) return@LaunchedEffect
        delta = d
        alpha.snapTo(1f)
        alpha.animateTo(0f, tween(DELTA_FADE_MS, delayMillis = SCORE_CHANGE_MS, easing = LinearEasing))
        delta = null
    }
    delta?.let { DeltaText(it, modifier.graphicsLayer { this.alpha = alpha.value }) }
}
