package app.pokihelp.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.domain.ALL_TYPES

@Composable
private fun Swatch(name: String, bg: Color, fg: Color) {
    Box(Modifier.size(width = 104.dp, height = 40.dp).background(bg, RectangleShape).padding(4.dp)) {
        Text(name, color = fg, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ColorRoles(c: ColorScheme) = FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Swatch("primary", c.primary, c.onPrimary)
    Swatch("primaryCont", c.primaryContainer, c.onPrimaryContainer)
    Swatch("secondaryCont", c.secondaryContainer, c.onSecondaryContainer)
    Swatch("tertiary", c.tertiary, c.onTertiary)
    Swatch("tertiaryCont", c.tertiaryContainer, c.onTertiaryContainer)
    Swatch("error", c.error, c.onError)
    Swatch("surface", c.surface, c.onSurface)
    Swatch("container", c.surfaceContainer, c.onSurface)
    Swatch("containerHigh", c.surfaceContainerHighest, c.onSurface)
    Swatch("inverse", c.inverseSurface, c.inverseOnSurface)
    Swatch("secondary", c.secondary, c.onSecondary)
    Swatch("errorCont", c.errorContainer, c.onErrorContainer)
    Swatch("outline", c.outline, c.surface)
    Swatch("outlineVar", c.outlineVariant, c.onSurface)
    val x = MaterialTheme.pokiColors
    Swatch("success", x.success, x.onSuccess)
    Swatch("successCont", x.successContainer, x.onSuccessContainer)
    Swatch("warning", x.warning, x.onWarning)
    Swatch("warningCont", x.warningContainer, x.onWarningContainer)
    Swatch("cardShadow", x.cardShadow, c.onSurface)
    Swatch("bevelHi", x.bevelHi, c.onSurface)
    Swatch("bevelLo", x.bevelLo, c.onSurface)
}

@Composable
private fun DesignSystemSheet() = Surface {
    Column(Modifier.padding(Spacing.screen), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        ColorRoles(MaterialTheme.colorScheme)
        val types = LocalPokiTypeColors.current
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ALL_TYPES.forEach { t -> Swatch(t, types[t].chip, types[t].onChip) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ALL_TYPES.forEach { t -> Swatch(t, types[t].tint, types[t].onTint) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ALL_TYPES.forEach { t -> Swatch(t, types[t].rim, Color.White) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ALL_TYPES.forEach { t -> Swatch(t, types[t].accent, types[t].tint) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Swatch("Physical", MoveCategoryColors.Physical, MoveCategoryColors.OnTile)
            Swatch("Special", MoveCategoryColors.Special, MoveCategoryColors.OnTile)
            Swatch("Status", MoveCategoryColors.Status, MoveCategoryColors.OnTile)
        }
        val t = MaterialTheme.typography
        Text("Display S 36", style = t.displaySmall)
        Text("Headline M 28", style = t.headlineMedium)
        Text("Headline S 24", style = t.headlineSmall)
        Text("Title L 22", style = t.titleLarge)
        Text("Title M 16", style = t.titleMedium)
        Text("Body L 16", style = t.bodyLarge)
        Text("Body M 14", style = t.bodyMedium)
        Text("Label L 14", style = t.labelLarge)
        Text("Label M 12", style = t.labelMedium)
        Text("HP 252 / Atk 187 / Spe 0123456789", style = NumberStyle)
    }
}

@Preview(name = "Light", showBackground = true, heightDp = 900)
@Composable private fun DesignSystemLight() = PokiHelpTheme(darkTheme = false) { DesignSystemSheet() }

@Preview(name = "Dark", showBackground = true, heightDp = 900)
@Composable private fun DesignSystemDark() = PokiHelpTheme(darkTheme = true) { DesignSystemSheet() }
