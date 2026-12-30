package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance


val PokiLightColors = lightColorScheme(
    primary = Color(0xFF8F4400),
    onPrimary = Color(0xFFFFF9EC),
    primaryContainer = Color(0xFFFFC83D),
    onPrimaryContainer = Color(0xFF2A1F35),
    secondary = Color(0xFF00617F),
    onSecondary = Color(0xFFFFF9EC),
    secondaryContainer = Color(0xFF8FE0FA),
    onSecondaryContainer = Color(0xFF062A38),
    tertiary = Color(0xFFA3204F),
    onTertiary = Color(0xFFFFF9EC),
    tertiaryContainer = Color(0xFFFFC1D4),
    onTertiaryContainer = Color(0xFF3D0A1E),
    error = Color(0xFFB42318),
    onError = Color(0xFFFFF9EC),
    errorContainer = Color(0xFFFFC7BF),
    onErrorContainer = Color(0xFF410603),
    background = Color(0xFFFBF6EA),
    surface = Color(0xFFFBF6EA),
    onSurface = Color(0xFF2A1F35),
    onBackground = Color(0xFF2A1F35),
    surfaceVariant = Color(0xFFE0D2B4),
    surfaceTint = Color(0xFFFBF6EA),
    onSurfaceVariant = Color(0xFF5A4C62),
    outline = Color(0xFF2A1F35),
    outlineVariant = Color(0xFFC4B48E), // was #C9B994 at 1.79:1; card edges need 1.8:1
    scrim = Color(0xFF2A1F35),
    inverseSurface = Color(0xFF2A1F35),
    inverseOnSurface = Color(0xFFFBF6EA),
    inversePrimary = Color(0xFFFFC83D),
    surfaceContainerLowest = Color(0xFFFFFDF7),
    surfaceContainerLow = Color(0xFFF5EEDD),
    surfaceContainer = Color(0xFFEFE6D0),
    surfaceContainerHigh = Color(0xFFE8DCC2),
    surfaceContainerHighest = Color(0xFFE0D2B4),
)

val PokiLightExtended = PokiExtendedColors(
    success = Color(0xFF1C6E31),
    onSuccess = Color(0xFFFFF9EC),
    successContainer = Color(0xFFB6EBC1),
    onSuccessContainer = Color(0xFF08300F),
    warning = Color(0xFF7A5300),
    onWarning = Color(0xFFFFF9EC),
    warningContainer = Color(0xFFFFD2A1),
    onWarningContainer = Color(0xFF341500),
    shadow = Color(0x382A1F35), // HD: the ink at 22%
    cardShadow = Color(0x382A1F35),
    scrim = Color(0x8C2A1F35), // the ink at 55%
    slabStep = Color(0xFFD9C9A6),
    accentHi = Color(0xFFFFE38A), accentStep = Color(0xFFC99418),
    navTop = Color(0xFFEFE6D0), navBottom = Color(0xFFE8DCC2), navTrim = Color(0xFFFFC83D), navTrimDark = Color(0xFF2A1F35), // parchment bar, ink edge under the gold
    navLabel = Color(0xFF5F516A), navLabelActive = Color(0xFF2A1F35), navPedestal = Color(0xFFD9CBA8), navIndicator = Color(0xFF8F4400),
    cardFill = Color(0xFFFFFDF7), raisedFill = Color(0xFFFFFDF7), tileFill = Color(0xFFFFFDF7),
    value = Color(0xFF00617F), selectedValue = Color(0xFF6EDAFF), track = Color(0xFFD8CAA9), barGain = Color(0xFF2FAE4E), barNature = Color(0xFFF0861A),
)

val PokiDarkColors = darkColorScheme(
    primary = Color(0xFFFFC83D),
    onPrimary = Color(0xFF1C1405),
    primaryContainer = Color(0xFFFFC83D),
    onPrimaryContainer = Color(0xFF1C1405),
    secondary = Color(0xFF6EDAFF),
    onSecondary = Color(0xFF04212C),
    secondaryContainer = Color(0xFF16496A),
    onSecondaryContainer = Color(0xFFC8F2FF),
    tertiary = Color(0xFFFF86B0),
    onTertiary = Color(0xFF330716),
    tertiaryContainer = Color(0xFF5E2040),
    onTertiaryContainer = Color(0xFFFFD9E6),
    error = Color(0xFFFF8577), // was #FF7466: 4.2:1 on the night tile fill; red words (weak counts, Missing) now 4.7:1 on every fill
    onError = Color(0xFF2B0402),
    errorContainer = Color(0xFF621A14),
    onErrorContainer = Color(0xFFFFDAD4),
    background = Color(0xFF0C0D26),
    surface = Color(0xFF0C0D26),
    onSurface = Color(0xFFF6EEDA),
    onBackground = Color(0xFFF6EEDA),
    surfaceVariant = Color(0xFF323866),
    surfaceTint = Color(0xFF0C0D26),
    onSurfaceVariant = Color(0xFFCACDEB),
    outline = Color(0xFF7479AE), // 4.6:1 on the page; the old #04051A vanished into it
    outlineVariant = Color(0xFF4A5190), // was #3E4580; the design's night card line
    scrim = Color(0xFF04051A),
    inverseSurface = Color(0xFFF6EEDA),
    inverseOnSurface = Color(0xFF0C0D26),
    inversePrimary = Color(0xFF8F4400),
    surfaceContainerLowest = Color(0xFF07081C),
    surfaceContainerLow = Color(0xFF1A1D40),
    surfaceContainer = Color(0xFF20244B),
    surfaceContainerHigh = Color(0xFF282D58),
    surfaceContainerHighest = Color(0xFF323866),
)

val PokiDarkExtended = PokiExtendedColors(
    success = Color(0xFF62E080),
    onSuccess = Color(0xFF062B10),
    successContainer = Color(0xFF17502A),
    onSuccessContainer = Color(0xFFCFF7D7),
    warning = Color(0xFFFFB870),
    onWarning = Color(0xFF2E1700),
    warningContainer = Color(0xFF5E3810),
    onWarningContainer = Color(0xFFFFE4C4),
    shadow = Color(0x73000000), // HD: black at 45%
    cardShadow = Color(0x73000000),
    scrim = Color(0x99000000), // black at 60%
    slabStep = Color(0xFF3A4078),
    accentHi = Color(0xFFFFE38A), accentStep = Color(0xFFC99418),
    navTop = Color(0xFF2E2560), navBottom = Color(0xFF231C4C), navTrim = Color(0xFFFFC83D), navTrimDark = Color(0xFF6B4A00),
    navLabel = Color(0xFFB9B0E8), navLabelActive = Color(0xFFFFE38A), navPedestal = Color(0xFF1A1440), navIndicator = Color(0xFFFFC83D),
    cardFill = Color(0xFF1A1D40), raisedFill = Color(0xFF282D58), tileFill = Color(0xFF323866),
    value = Color(0xFF6EDAFF), selectedValue = Color(0xFF00617F), track = Color(0xFF3B4178), barGain = Color(0xFF62E080), barNature = Color(0xFFFFB870),
)

/** True when the bottom bar is a light (parchment) fill: its icons then use the on-page colourings. */
val PokiExtendedColors.navBarIsLight: Boolean get() = navTop.luminance() > 0.5f

/** Roles Material 3 lacks: verdict greens/ambers, hard shadows and bevels. */
@Immutable
data class PokiExtendedColors(
    val success: Color, val onSuccess: Color, val successContainer: Color, val onSuccessContainer: Color,
    val warning: Color, val onWarning: Color, val warningContainer: Color, val onWarningContainer: Color,
    val shadow: Color, val cardShadow: Color, val scrim: Color,
    val slabStep: Color,
    val accentHi: Color, val accentStep: Color,
    val navTop: Color, val navBottom: Color, val navTrim: Color, val navTrimDark: Color,
    val navLabel: Color, val navLabelActive: Color, val navPedestal: Color, val navIndicator: Color,
    /** Fills that step lighter with height in night: cards, then inputs/secondary buttons/switch tracks, then item and icon tiles. */
    val cardFill: Color, val raisedFill: Color, val tileFill: Color,
    /** A set value (teal); [selectedValue] is the same on the ink fill of a chosen row; [track] is the empty groove under a bar or slider. */
    val value: Color, val selectedValue: Color, val track: Color,
    /** Fills beside [value] in a stat bar: Stat Points, and what a nature adds. Never for text: [success] and [warning] are. */
    val barGain: Color, val barNature: Color,
)

val LocalPokiExtendedColors = staticCompositionLocalOf { PokiLightExtended }

val MaterialTheme.pokiColors: PokiExtendedColors @Composable get() = LocalPokiExtendedColors.current

/** Fixed HP bar colors, the same in both themes. */
object HpBarColors {
    val Track = Color(0xFF3A2F4A)
    val HpLeft = Color(0xFF4CC764)
    val RollA = Color(0xFFFFD447)
    val RollB = Color(0xFFB88A00)
    val Ink = Color(0xFF1C1428)
}

/** WCAG 2 contrast ratio of two opaque colours, 1.0 to 21.0. */
internal fun contrast(a: Color, b: Color): Double {
    val la = a.luminance() + 0.05
    val lb = b.luminance() + 0.05
    return maxOf(la, lb) / minOf(la, lb)
}

/**
 * [ink] made as quiet as [alpha] over [background], stepped back up until it reads at [minRatio]:1 (WCAG AA for body text by default).
 * Muted numbers on type tints (a dex number on the Electric header) keep their hierarchy without falling under 4.5:1.
 */
fun quietInk(ink: Color, background: Color, alpha: Float = 0.7f, minRatio: Double = 4.5): Color {
    var a = alpha
    while (a < 1f && contrast(ink.copy(alpha = a).compositeOver(background), background) < minRatio) a = minOf(1f, a + 0.05f)
    return ink.copy(alpha = a).compositeOver(background)
}
