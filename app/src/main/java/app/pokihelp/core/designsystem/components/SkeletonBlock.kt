package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion

/** Size it with [modifier]. Blocks in surfaceContainerHighest; a 2-step pulse, static with reduced motion. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = PixelShapes.c4) {
    val alpha = if (rememberReducedMotion()) 1f else rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.6f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PokiMotion.bobFrameMs, easing = PokiMotion.stepEasing(2)), RepeatMode.Reverse), label = "alpha",
    ).value
    Box(modifier.alpha(alpha).background(MaterialTheme.colorScheme.surfaceContainerHighest, shape))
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
