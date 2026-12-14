package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/** Kept for existing callers; the 14-bit look is SpriteSlot. Screens switch to SpriteSlot in Steps 4-7, then this goes. */
@Composable
fun SpriteDisc(
    spriteId: String?,
    primaryType: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shiny: Boolean = false,
    contentDescription: String?,
    containerColor: Color? = null,
    style: SpriteStyle = SpriteStyle.Pixel,
    bobUp: (() -> Boolean)? = null,
) = SpriteSlot(spriteId, primaryType, size, modifier, shiny, contentDescription, containerColor, style, bobUp)
