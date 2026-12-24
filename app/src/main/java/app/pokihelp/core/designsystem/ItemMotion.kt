package app.pokihelp.core.designsystem

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Specs for `Modifier.animateItem` on keyed lists the user adds to, removes from or reorders (item 13): a short fade and
 * move in whole steps ([PokiMotion.sharedElementMs] in [PokiMotion.sharedElementSteps] steps). All null under reduced
 * motion, so items appear, go and move at once.
 */
@Immutable
class ItemMotion internal constructor(
    val fadeIn: FiniteAnimationSpec<Float>?,
    val placement: FiniteAnimationSpec<IntOffset>?,
    val fadeOut: FiniteAnimationSpec<Float>?,
    /** For a non-lazy block that grows or shrinks when a row comes or goes (`animateContentSize`); null = snap. */
    val size: FiniteAnimationSpec<IntSize>?,
) {
    val still: Boolean get() = fadeIn == null && placement == null && fadeOut == null && size == null
}

/** The [ItemMotion] for reduced motion on or off. */
fun itemMotion(reduced: Boolean): ItemMotion =
    if (reduced) ItemMotion(null, null, null, null)
    else ItemMotion(stepped(), stepped(), stepped(), stepped())

private fun <T> stepped(): FiniteAnimationSpec<T> =
    tween(PokiMotion.sharedElementMs, easing = PokiMotion.stepEasing(PokiMotion.sharedElementSteps))

@Composable
fun rememberItemMotion(): ItemMotion {
    val reduced = rememberReducedMotion()
    return remember(reduced) { itemMotion(reduced) }
}
