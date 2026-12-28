package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.rememberReducedMotion

/** What a [SpriteSlot] shows for the picture it was asked for. */
enum class SlotPicture {
    Loading, Shown,

    /** The sprite source has no such picture. */
    Missing,

    /** It could not be fetched just now (no network): worth asking for again later. */
    Offline,
}

/** How long the shiny colours take to fade in or out over the normal ones. */
internal const val SHINY_FADE_MS = 150

internal const val SHOW_SHINY = "Show shiny"
internal const val SHOW_NORMAL = "Show normal"

/** The line under a sprite asked for in shiny that shows its normal colours; null while there is nothing to explain. */
internal fun shinyNote(shiny: Boolean, picture: SlotPicture): String? = when {
    !shiny -> null
    picture == SlotPicture.Missing -> "No shiny picture yet"
    picture == SlotPicture.Offline -> "Couldn't load the shiny picture"
    else -> null
}

/** The bare sparkle in a pop-up's header, before its Close: an outline for normal colours, filled for shiny. Ink, never gold. */
@Composable
fun ShinyToggleButton(shiny: Boolean, onShiny: (Boolean) -> Unit) = PixelIconButton(
    if (shiny) PixelIcons.twinkleFilled else PixelIcons.twinkle, if (shiny) SHOW_NORMAL else SHOW_SHINY, { onShiny(!shiny) }, boxed = false,
)

/**
 * A sprite that switches between its normal and [shiny] colours with a short fade (none under reduced motion). The shiny picture
 * fades in over the normal one only once it has loaded, so a missing shiny sprite, or no network, leaves the normal colours;
 * [onShinyPicture] then tells the caller why ([shinyNote]). Opened already shiny, it loads as the shiny picture from the start.
 */
@Composable
fun ShinySprite(
    spriteId: String, primaryType: String, size: Dp, shiny: Boolean, name: String, modifier: Modifier = Modifier,
    uncropped: Boolean = false, tapRetries: Boolean = true, framed: Boolean = true, onShinyPicture: (SlotPicture) -> Unit = {},
) = key(spriteId) {
    val openedShiny = remember { shiny }
    var picture by remember { mutableStateOf(SlotPicture.Loading) }
    val report by rememberUpdatedState(onShinyPicture)
    val over = shiny && (picture == SlotPicture.Shown || (openedShiny && picture == SlotPicture.Loading))
    val fade by animateFloatAsState(if (over) 1f else 0f, if (rememberReducedMotion()) snap() else tween(SHINY_FADE_MS), label = "shiny")
    val spoken = if (shiny && picture == SlotPicture.Shown) "$name, shiny" else name
    Box(modifier.semantics(mergeDescendants = true) { contentDescription = spoken }) {
        SpriteSlot(spriteId, primaryType, size, contentDescription = null, uncropped = uncropped, framed = framed, peekable = false, tapRetries = tapRetries)
        // The tile is drawn with it, over the same tile: the frame stands still while the colours change.
        if (shiny || fade > 0f) SpriteSlot(
            spriteId, primaryType, size, Modifier.graphicsLayer { alpha = fade }, shiny = true, contentDescription = null,
            uncropped = uncropped, framed = framed, peekable = false, tapRetries = false, onPicture = { picture = it; report(it) },
        )
    }
}
