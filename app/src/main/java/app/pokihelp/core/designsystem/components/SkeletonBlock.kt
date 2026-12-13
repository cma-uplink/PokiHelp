package app.pokihelp.core.designsystem.components

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme

/** Size it with [modifier]. Static when the system animator scale is 0 (reduced motion). */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.small) {
    val resolver = LocalContext.current.contentResolver
    val animate = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    val alpha = if (animate) {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 0.5f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha",
        ).value
    } else 1f
    Box(
        modifier.alpha(alpha).background(MaterialTheme.colorScheme.surfaceVariant, shape)
    )
}

@Preview(showBackground = true) @Composable private fun SkeletonLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { Row { SkeletonBlock(Modifier.width(120.dp).height(16.dp)) } } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun SkeletonDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { SkeletonBlock(Modifier.fillMaxWidth().height(48.dp)) } }
