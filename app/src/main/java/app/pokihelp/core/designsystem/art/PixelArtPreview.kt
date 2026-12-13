package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
private fun ArtSheet(bg: Color, ink: Color) {
    Column(Modifier.background(bg).verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelIcons.all.entries.chunked(6).forEach { chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                chunk.forEach { (name, v) ->
                    PixelImage(v, 16, 16.dp, name, tint = ink)
                    PixelImage(v, 16, 32.dp, name, tint = ink)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bitto.all.forEach { PixelImage(it, 24, 72.dp, null) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            PixelImage(SpriteSlotArt.silhouette, 24, 48.dp, null, tint = ink.copy(alpha = 0.45f))
            PedestalSize.entries.forEach {
                PixelImage(
                    SpriteSlotArt.pedestal(it, Color(0xFF4C8DFF), Color(0xFF2F5FB8), bg),
                    it.width, it.width.dp, null,
                )
            }
        }
    }
}

@Preview(name = "Pixel art light", widthDp = 420, heightDp = 640)
@Composable
private fun PixelArtLightPreview() = ArtSheet(Color(0xFFF6EAD3), Color(0xFF1C1428))

@Preview(name = "Pixel art dark", widthDp = 420, heightDp = 640)
@Composable
private fun PixelArtDarkPreview() = ArtSheet(Color(0xFF14172E), Color(0xFFFFF9EC))
