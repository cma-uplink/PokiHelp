package app.pokihelp.core.designsystem

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/** Set once at the app root by [ProvideReducedMotion]; null means "not provided" (previews, tests): system setting only. */
val LocalReducedMotion = compositionLocalOf<Boolean?> { null }

@Composable
private fun systemReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** Provides reduced motion = in-app [pref] OR system animator scale 0 to everything below. */
@Composable
fun ProvideReducedMotion(pref: Boolean, content: @Composable () -> Unit) {
    val reduced = pref || systemReducedMotion()
    CompositionLocalProvider(LocalReducedMotion provides reduced, content = content)
}

/** True when the system animator scale is 0 or the in-app "Reduce motion" setting is on (see [ProvideReducedMotion]). */
@Composable
fun rememberReducedMotion(): Boolean = LocalReducedMotion.current ?: systemReducedMotion()

/** Expand/collapse transitions for AnimatedVisibility: a 100ms cross-fade only under reduced motion. */
@Composable
fun pokiExpandEnter(): EnterTransition =
    if (rememberReducedMotion()) fadeIn(tween(PokiMotion.reducedCrossfadeMs)) else fadeIn() + expandVertically()

@Composable
fun pokiExpandExit(): ExitTransition =
    if (rememberReducedMotion()) fadeOut(tween(PokiMotion.reducedCrossfadeMs)) else fadeOut() + shrinkVertically()
