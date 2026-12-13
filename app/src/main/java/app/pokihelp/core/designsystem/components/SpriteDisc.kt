package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import app.pokihelp.R
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.Sprites

/** Sprite on a type-tinted circle. Null [spriteId] draws the dashed "not cached" disc. */
@Composable
fun SpriteDisc(
    spriteId: String?,
    primaryType: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shiny: Boolean = false,
    contentDescription: String?,
    containerColor: Color? = null,
) {
    val c = LocalPokiTypeColors.current[primaryType]
    val a11y = Modifier.semantics { if (contentDescription != null) this.contentDescription = contentDescription }
    if (spriteId == null) {
        val dash = MaterialTheme.colorScheme.outline
        Box(
            modifier.size(size).then(a11y).drawBehind {
                drawCircle(dash, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
            },
            contentAlignment = Alignment.Center,
        ) { Silhouette(size, dash) }
        return
    }
    Box(modifier.size(size).then(a11y).clip(CircleShape).background(containerColor ?: c.tint), contentAlignment = Alignment.Center) {
        SubcomposeAsyncImage(
            model = Sprites.home(spriteId, shiny),
            contentDescription = null,
            modifier = Modifier.size(size).padding(size * 0.06f),
            contentScale = ContentScale.Fit,
            loading = { Silhouette(size, c.onTint) },
            error = { Silhouette(size, c.onTint) },
        )
    }
}

@Composable
private fun Silhouette(size: Dp, color: Color) {
    Image(
        painterResource(R.drawable.ic_catalog), null,
        Modifier.size(40.dp.coerceAtMost(size * 0.5f)).alpha(0.4f),
        colorFilter = ColorFilter.tint(color),
    )
}

@Preview(showBackground = true) @Composable private fun SpriteLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { SpriteDisc("rillaboom", "grass", 96.dp, contentDescription = "Rillaboom") } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun SpriteDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { SpriteDisc(null, "grass", 96.dp, contentDescription = "Not cached") } }
@Preview(showBackground = true, backgroundColor = 0xFFE8F5E0) @Composable private fun SpriteCustomLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { SpriteDisc("rillaboom", "grass", 96.dp, contentDescription = "Rillaboom", containerColor = Color.White.copy(alpha = 0.6f)) }
@Preview(showBackground = true, backgroundColor = 0xFF1F2A1A) @Composable private fun SpriteCustomDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { SpriteDisc("rillaboom", "grass", 96.dp, contentDescription = "Rillaboom", containerColor = Color.White.copy(alpha = 0.15f)) }
