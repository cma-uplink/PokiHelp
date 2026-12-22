package app.pokihelp.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.rememberReducedMotion

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The current NavHost destination's AnimatedContentScope. */
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Handoff 2: the list sprite disc morphs into the detail hero disc, and the name into the title.
 * Both ends pass the same [key]. Outside a NavHost destination (previews, sheets) it does nothing, and under reduced
 * motion neither: the detail page then simply cross-fades in.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPokemon(key: String, text: Boolean = false): Modifier {
    if (rememberReducedMotion()) return this
    val shared = LocalSharedTransitionScope.current ?: return this
    val anim = LocalNavAnimatedScope.current ?: return this
    return with(shared) {
        val state = rememberSharedContentState(key)
        if (text) {
            this@sharedPokemon.sharedBounds(state, anim, resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds())
        } else {
            this@sharedPokemon.sharedElement(state, anim, boundsTransform = BoundsTransform { _, _ -> Motion.spriteSpring() })
        }
    }
}

/**
 * False while this destination's nav transition runs (the shared-element flight rides on it, so this covers the flight too);
 * true once it has settled, and always true outside a NavHost destination.
 */
@Composable
fun navEntrySettled(): Boolean {
    val t = LocalNavAnimatedScope.current?.transition ?: return true
    return t.currentState == EnterExitState.Visible && t.targetState == EnterExitState.Visible
}
