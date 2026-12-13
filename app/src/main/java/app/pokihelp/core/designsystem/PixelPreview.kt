package app.pokihelp.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

// Preview-only colors copied from the handoff.
private data class Swatch(val page: Color, val fill: Color, val border: Color, val shadow: Color, val hi: Color, val lo: Color)

private val LightSwatch = Swatch(Color(0xFFF4EBD8), Color(0xFFFFC83D), Color(0xFF1C1428), Color(0xFF1C1428), Color(0x66FFFFFF), Color(0x40000000))
private val DarkSwatch = Swatch(Color(0xFF121430), Color(0xFFFFC83D), Color(0xFFF4EBD8), Color(0xFF05060F), Color(0x66FFFFFF), Color(0x40000000))

@Composable
private fun PixelShapesSheet(c: Swatch) {
    val shapes = listOf(PixelShapes.c2 to 2.dp, PixelShapes.c4 to 4.dp, PixelShapes.c6 to 4.dp, PixelShapes.c8 to 4.dp)
    Column(Modifier.background(c.page).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // rest, pressed, disabled for each shape
        shapes.forEach { (shape, off) ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(0, 1, 2).forEach { state ->
                    Box(
                        Modifier.size(64.dp).pixelSurface(
                            shape, c.fill, c.border, c.shadow, off, true, c.hi, c.lo,
                            pressed = state == 1, enabled = state != 2,
                        )
                    )
                }
                // standalone modifiers: border only, shadow only, bevel only
                Box(Modifier.size(64.dp).background(c.fill).pixelBorder(2.dp, c.border, shape))
                Box(Modifier.size(64.dp).hardShadow(off, c.shadow, shape).background(c.fill))
                Box(Modifier.size(64.dp).background(c.fill).pixelBevel(c.hi, c.lo, shape))
            }
        }
        Box(Modifier.size(140.dp, 48.dp).pixelSurface(PixelShapes.c8Top, c.fill, c.border, c.shadow, 0.dp, true, c.hi, c.lo))
        Box(Modifier.size(140.dp, 48.dp).pixelSurface(PixelShapes.c8Bottom, c.fill, c.border, c.shadow, 0.dp, true, c.hi, c.lo))
    }
}

@Preview(showBackground = true, widthDp = 520, heightDp = 560) @Composable private fun PixelShapesLight() = PixelShapesSheet(LightSwatch)
@Preview(showBackground = true, widthDp = 520, heightDp = 560) @Composable private fun PixelShapesDark() = PixelShapesSheet(DarkSwatch)
