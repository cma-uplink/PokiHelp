package app.pokihelp.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val PokiLightColors = lightColorScheme(
    primary = Color(0xFF545A92), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E0FF), onPrimaryContainer = Color(0xFF3D4279),
    secondary = Color(0xFF5C5D72), secondaryContainer = Color(0xFFE1E0F9), onSecondaryContainer = Color(0xFF444559),
    tertiary = Color(0xFF78536B), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7EF), onTertiaryContainer = Color(0xFF5E3C53),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFFBF8FF), onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFBF8FF), onSurface = Color(0xFF1B1B21), onSurfaceVariant = Color(0xFF46464F),
    outline = Color(0xFF777680), outlineVariant = Color(0xFFC7C5D0),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF4), surfaceContainerHigh = Color(0xFFEAE7EF),
    surfaceContainerHighest = Color(0xFFE4E1E9),
    inverseSurface = Color(0xFF303036), inverseOnSurface = Color(0xFFF2EFF7), inversePrimary = Color(0xFFBDC2FF),
)

val PokiDarkColors = darkColorScheme(
    primary = Color(0xFFBDC2FF), onPrimary = Color(0xFF262B61),
    primaryContainer = Color(0xFF3D4279), onPrimaryContainer = Color(0xFFE0E0FF),
    secondary = Color(0xFFC4C4DD), secondaryContainer = Color(0xFF444559), onSecondaryContainer = Color(0xFFE1E0F9),
    tertiary = Color(0xFFE7B9D5), onTertiary = Color(0xFF45263C),
    tertiaryContainer = Color(0xFF5E3C53), onTertiaryContainer = Color(0xFFFFD7EF),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF131318), onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF131318), onSurface = Color(0xFFE4E1E9), onSurfaceVariant = Color(0xFFC7C5D0),
    outline = Color(0xFF91909A), outlineVariant = Color(0xFF46464F),
    surfaceContainerLowest = Color(0xFF0D0E13), surfaceContainerLow = Color(0xFF1B1B21),
    surfaceContainer = Color(0xFF1F1F25), surfaceContainerHigh = Color(0xFF2A292F),
    surfaceContainerHighest = Color(0xFF34343A),
    inverseSurface = Color(0xFFE4E1E9), inverseOnSurface = Color(0xFF303036), inversePrimary = Color(0xFF545A92),
)
