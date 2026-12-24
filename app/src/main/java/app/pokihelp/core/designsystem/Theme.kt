package app.pokihelp.core.designsystem

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.core.designsystem.components.LocalRowMetrics
import app.pokihelp.core.designsystem.components.ProvideRowMetrics

@Composable
fun PokiHelpTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Pixel-font chrome stops growing at ChromeMaxFontScale so large text doesn't balloon labels, chips and bars.
    val k = chromeTextScale(LocalDensity.current.fontScale)
    val type = remember(k) { PokiTypography.Default.withChromeScale(k) }
    val m3 = remember(k) { if (k == 1f) PokiM3Typography else pokiM3Typography(type) }
    CompositionLocalProvider(
        LocalPokiTypography provides type,
        LocalPokiTypeColors provides pokiTypeColors(darkTheme),
        LocalPokiExtendedColors provides if (darkTheme) PokiDarkExtended else PokiLightExtended,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) PokiDarkColors else PokiLightColors,
            typography = m3, shapes = PokiShapes,
        ) {
            // MaterialTheme provides the round ripple as LocalIndication; every plain clickable below gets the pixel press instead.
            CompositionLocalProvider(LocalIndication provides PixelIndication) {
                // One text measurer and width cache for every list row in the app; a nested theme keeps the outer one.
                if (LocalRowMetrics.current == null) ProvideRowMetrics(content) else content()
            }
        }
    }
}
