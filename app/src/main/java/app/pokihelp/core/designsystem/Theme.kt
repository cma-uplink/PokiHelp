package app.pokihelp.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun PokiHelpTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalPokiTypeColors provides pokiTypeColors(darkTheme),
        LocalPokiExtendedColors provides if (darkTheme) PokiDarkExtended else PokiLightExtended,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) PokiDarkColors else PokiLightColors,
            typography = PokiM3Typography, shapes = PokiShapes, content = content,
        )
    }
}
