package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.PokiHelpTheme
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
private fun ArtSheet() {
    val bg = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    Column(Modifier.background(bg).verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelIcons.all.entries.chunked(6).forEach { chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                chunk.forEach { (name, v) ->
                    PixelImage(v, 16.dp, name, tint = ink)
                    PixelImage(v, 32.dp, name, tint = ink)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BittoPose.entries.filter { Bitto.key(it, Bitto.SMALL, false) in BittoFrames.data }.forEach { BittoImage(it, 74.dp) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            PixelImage(SpriteSlotArt.silhouette, 48.dp, null, tint = ink.copy(alpha = 0.45f))
            PedestalSize.entries.forEach {
                PixelImage(
                    SpriteSlotArt.pedestal(it, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.outline, bg),
                    it.width.dp, null,
                )
            }
        }
    }
}

@Preview(name = "Pixel art light", widthDp = 420, heightDp = 640)
@Composable
private fun PixelArtLightPreview() = PokiHelpTheme(darkTheme = false) { ArtSheet() }

@Preview(name = "Pixel art dark", widthDp = 420, heightDp = 640)
@Composable
private fun PixelArtDarkPreview() = PokiHelpTheme(darkTheme = true) { ArtSheet() }
