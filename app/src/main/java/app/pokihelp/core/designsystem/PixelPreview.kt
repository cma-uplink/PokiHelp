package app.pokihelp.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
private fun PixelShapesSheet() {
    val cs = MaterialTheme.colorScheme
    val page = cs.surface; val fill = cs.primaryContainer; val border = cs.outline
    val ramp = slabRampFor(fill)
    val shapes = listOf(PixelShapes.c2, PixelShapes.c4, PixelShapes.c6, PixelShapes.c8)
    Column(Modifier.background(page).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // flat, slab, pressed and disabled for each shape
        shapes.forEach { shape ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                val quiet = disabledLook(cs)
                Box(Modifier.size(64.dp).pixelSurface(shape, fill, border))
                Box(Modifier.size(64.dp).pixelSurface(shape, fill, border, depth = SlabDepth.Raised, ramp = ramp))
                Box(Modifier.size(64.dp).pixelSurface(shape, fill, border, pressed = true, depth = SlabDepth.Raised, ramp = ramp))
                Box(Modifier.size(64.dp).pixelSurface(shape, quiet.fill, quiet.border, enabled = false))
                // standalone modifier: border only
                Box(Modifier.size(64.dp).background(fill).pixelBorder(color = border, shape = shape))
            }
        }
        Box(Modifier.size(140.dp, 48.dp).pixelSurface(PixelShapes.c8Top, fill, border))
        Box(Modifier.size(140.dp, 48.dp).pixelSurface(PixelShapes.c8Bottom, fill, border))
    }
}
@Preview(showBackground = true, widthDp = 520, heightDp = 560) @Composable private fun PixelShapesLight() = PokiHelpTheme(darkTheme = false) { PixelShapesSheet() }
@Preview(showBackground = true, widthDp = 520, heightDp = 560) @Composable private fun PixelShapesDark() = PokiHelpTheme(darkTheme = true) { PixelShapesSheet() }
