package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelGlyphs

/**
 * A multiplier ("×4", "½", "×1*") in the hand-drawn pixel numerals, at the whole scale nearest to [capHeight] (which follows
 * the font scale). Text the numerals don't cover falls back to [style]. [contentDescription] is what TalkBack reads ("half").
 */
@Composable
fun PixelNumber(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    capHeight: TextUnit = 10.sp,
    style: TextStyle = TextStyle.Default,
    contentDescription: String? = null,
) {
    val art = remember(text) { PixelGlyphs.word(text) }
    if (art == null) {
        Text(text, modifier, style = style, color = color, maxLines = 1)
        return
    }
    val density = LocalDensity.current
    val k = PixelArt.nearestScale(PixelGlyphs.HEIGHT, with(density) { capHeight.toDp() }.value, density.density)
    val w = with(density) { (art.viewportWidth.toInt() * k).toDp() }
    val h = with(density) { (PixelGlyphs.HEIGHT * k).toDp() }
    Image(rememberVectorPainter(art), contentDescription, modifier.size(w, h), colorFilter = ColorFilter.tint(color))
}
