package app.pokihelp.core.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.ItemArt
import app.pokihelp.core.designsystem.pokiColors

/**
 * An item's picture in its c2 box: the card fill with a soft edge, 40dp in lists and smaller in fields. [edge] is the ink outline
 * where the box is a badge on a sprite ([SpriteSlot]). Decorative: the item's name always sits beside it.
 */
@Composable
fun ItemTile(id: String, megaTypes: List<String>?, modifier: Modifier = Modifier, size: Dp = 40.dp, edge: Color = MaterialTheme.colorScheme.outlineVariant) {
    PixelSurface(modifier.size(size), shape = PixelShapes.c2, color = MaterialTheme.pokiColors.cardFill, border = edge, role = null) {
        ItemArt(id, megaTypes, size, Modifier.align(Alignment.Center))
    }
}
