package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.domain.Sprites
import coil3.compose.AsyncImage
import coil3.network.HttpException
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage

/** Pixel = Showdown gen5 pixel sprites, integer-scaled and unfiltered (HOME fallback); Smooth = HOME renders. */
enum class SpriteStyle { Pixel, Smooth }

/** Type-tinted tile + pedestal + sprite, or the silhouette while it loads or isn't cached (handoff §1 SpriteSlot). */
@Composable
fun SpriteSlot(
    spriteId: String?,
    primaryType: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shiny: Boolean = false,
    contentDescription: String?,
    containerColor: Color? = null,
    style: SpriteStyle = SpriteStyle.Pixel,
) {
    val t = LocalPokiTypeColors.current[primaryType]
    val pedestalSize = when { size < 64.dp -> PedestalSize.Small; size < 112.dp -> PedestalSize.Medium; else -> PedestalSize.Large }
    val highlight = MaterialTheme.colorScheme.surfaceContainerLowest
    val pedestal = remember(pedestalSize, t, highlight) { SpriteSlotArt.pedestal(pedestalSize, t.accent, t.rim, highlight) }
    Box(
        modifier.size(size).semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .clip(if (size <= 32.dp) PixelShapes.c2 else PixelShapes.c4).background(containerColor ?: t.tint),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // PixelImage centres the w x 8 art in a square; push it down so it is a flat shadow at the tile's foot, under the sprite's feet.
        PixelImage(pedestal, pedestalSize.width, size * 0.8f, null, Modifier.offset(y = size * 0.4f * (1f - 8f / pedestalSize.width) - size * 0.04f))
        val silhouette: @Composable () -> Unit = {
            PixelImage(SpriteSlotArt.silhouette, 24, size * 0.5f, null, tint = t.onTint.copy(alpha = 0.45f))
        }
        Box(Modifier.size(size * 0.8f).padding(bottom = size * 0.1f).clip(RectangleShape), contentAlignment = Alignment.BottomCenter) {
            if (spriteId == null) { silhouette(); return@Box }
            val smooth: @Composable () -> Unit = {
                SubcomposeAsyncImage(
                    model = Sprites.home(spriteId, shiny), contentDescription = null, modifier = Modifier.size(size * 0.8f),
                    contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter, loading = { silhouette() }, error = { silhouette() },
                )
            }
            val boxPx = with(LocalDensity.current) { (size * 0.8f).roundToPx() }
            val scale = Sprites.pixelScale(Sprites.GEN5_PX, boxPx)
            val url = Sprites.gen5(spriteId, shiny)
            var useHome by remember(url) { mutableStateOf(Sprites.isGen5Missing(url)) }
            var loaded by remember(url) { mutableStateOf(false) }
            // Smooth style, tiles too small to crop safely, or no gen5 art (e.g. new Champions forms) -> HOME render.
            if (style == SpriteStyle.Smooth || scale == 0 || useHome) smooth() else {
                if (!loaded) silhouette() // outside the requiredSize image so it keeps its own size
                val drawDp = with(LocalDensity.current) { (Sprites.GEN5_PX * scale).toDp() }
                // Whole-number scale, no filtering; a box smaller than 96px crops the sprite's transparent margin.
                AsyncImage(
                    model = url, contentDescription = null, modifier = Modifier.requiredSize(drawDp),
                    contentScale = ContentScale.FillBounds, alignment = Alignment.BottomCenter, filterQuality = FilterQuality.None,
                    onState = {
                        if (it is AsyncImagePainter.State.Success) loaded = true
                        if (it is AsyncImagePainter.State.Error) {
                            // Only a 404 means "no gen5 art"; offline/transient errors still fall back but aren't remembered.
                            if ((it.result.throwable as? HttpException)?.response?.code == 404) Sprites.markGen5Missing(url)
                            useHome = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun SpriteSlotSamples() = Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
    SpriteSlot(null, "dragon", 56.dp, contentDescription = "Garchomp")
    SpriteSlot(null, "fire", 96.dp, contentDescription = "Incineroar")
    SpriteSlot(null, "dragon", 144.dp, contentDescription = "Garchomp")
}

@Preview(showBackground = true) @Composable private fun SlotLight() = PokiHelpTheme(darkTheme = false) { Surface { SpriteSlotSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SlotDark() = PokiHelpTheme(darkTheme = true) { Surface { SpriteSlotSamples() } }
