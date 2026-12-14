package app.pokihelp.feature.placeholder

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.PokiHelpTheme

@Composable
fun ComingSoonScreen(icon: Int, title: String, body: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // Scrolls in landscape; the min height keeps the content centred when it fits.
    BoxWithConstraints(modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(170.dp).rotate(8f).background(colors.tertiaryContainer, PixelShapes.c8))
            Box(Modifier.size(140.dp).background(colors.primaryContainer, PixelShapes.c8), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, Modifier.size(64.dp), tint = colors.onPrimaryContainer)
            }
            Surface(Modifier.align(Alignment.TopEnd), shape = PixelShapes.c4, color = colors.tertiary, contentColor = colors.onTertiary) {
                Text("Soon", Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
    }
    }
}

@Preview(showBackground = true) @Composable private fun SoonLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ComingSoonScreen(R.drawable.ic_insights, "Meta stats arrive soon", "Usage trends and top teammates.") } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun SoonDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ComingSoonScreen(R.drawable.ic_groups, "Teams arrive soon", "Build and analyze teams.") } }
