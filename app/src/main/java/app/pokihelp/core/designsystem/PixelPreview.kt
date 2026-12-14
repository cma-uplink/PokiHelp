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
    val pk = MaterialTheme.pokiColors
    val page = cs.surface; val fill = cs.primaryContainer; val border = cs.outline
    val shadow = pk.shadow; val hi = pk.bevelHi; val lo = pk.bevelLo
    val shapes = listOf(PixelShapes.c2 to 2.dp, PixelShapes.c4 to 4.dp, PixelShapes.c6 to 4.dp, PixelShapes.c8 to 4.dp)
    Column(Modifier.background(page).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // rest, pressed, disabled for each shape
        shapes.forEach { (shape, off) ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(0, 1, 2).forEach { state ->
                    Box(
                        Modifier.size(64.dp).pixelSurface(
                            shape, fill, border, shadow, off, true, hi, lo,
                            pressed = state == 1, enabled = state != 2,
                        )
                    )
                }
                // standalone modifiers: border only, shadow only, bevel only
                Box(Modifier.size(64.dp).background(fill).pixelBorder(color = border, shape = shape))
                Box(Modifier.size(64.dp).hardShadow(off, shadow, shape).background(fill))
                Box(Modifier.size(64.dp).background(fill).pixelBevel(hi, lo, shape))
            }
        }
        Box(Modifier.size(140.dp, 48.dp).pixelSurface(PixelShapes.c8Top, fill, border, shadow, 0.dp, true, hi, lo))
        Box(Modifier.size(140.dp, 48.dp).pixelSurface(PixelShapes.c8Bottom, fill, border, shadow, 0.dp, true, hi, lo))
    }
}

@Preview(showBackground = true, widthDp = 520, heightDp = 560) @Composable private fun PixelShapesLight() = PokiHelpTheme(darkTheme = false) { PixelShapesSheet() }
@Preview(showBackground = true, widthDp = 520, heightDp = 560) @Composable private fun PixelShapesDark() = PokiHelpTheme(darkTheme = true) { PixelShapesSheet() }
