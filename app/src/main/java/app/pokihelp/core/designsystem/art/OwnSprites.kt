package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Sprites drawn in code for Champions forms that have no sprite file (spec J §9, e.g. new Megas). [SpriteSlot] draws one,
 * whole-number scaled, when the sprite file is missing; a real sprite file always wins, so a drawn one is replaced as soon
 * as the file exists. J0 registers none; J6 fills [forId].
 */
object OwnSprites {
    /**
     * The drawn sprite for the sprite id [id] (the id passed to SpriteSlot, e.g. "scraftymega"), or null when none is drawn.
     * The art is a [PixelArt.grid] vector on the gen5 sprite canvas (96x96 art px), so it scales like the real sprites.
     */
    fun forId(id: String): ImageVector? = null
}
