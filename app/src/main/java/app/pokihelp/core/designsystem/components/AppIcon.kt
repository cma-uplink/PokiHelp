package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.LocalPokiExtendedColors
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.art.AppIcons
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.gridFor

/** True when the theme is the dark one, which picks the dark colouring of the 16-px icons. */
@Composable
@ReadOnlyComposable
internal fun isDarkIcons(): Boolean = LocalPokiExtendedColors.current == PokiDarkExtended

/**
 * The icon for [meaning] in the current theme's colouring, for places that take an [ImageVector] (buttons, sheet rows).
 * [onGold]: it sits on a selected tile's gold fill, which both themes share, so it keeps the light colouring's dark ink.
 * [onSelection]: it sits on the selection fill (UI audit A1: ink by day, cream by night), so it takes the other theme's colouring.
 */
@Composable
@ReadOnlyComposable
fun appIconVector(meaning: IconMeaning, onGold: Boolean = false, onSelection: Boolean = false): ImageVector =
    AppIcons.get(meaning, iconColouringDark(isDarkIcons(), onGold, onSelection))

/**
 * The dark colouring's pale outline vanishes on gold (seen on the dark-mode shiny toggle), so gold takes the light one. The
 * selection fill is the inverse surface, so an icon on it takes the opposite theme's colouring: pale outline on the day ink,
 * dark outline on the night cream.
 */
internal fun iconColouringDark(darkTheme: Boolean, onGold: Boolean, onSelection: Boolean = false): Boolean =
    if (onSelection) !darkTheme else darkTheme && !onGold

/**
 * The icon for [meaning] at the largest whole-number scale that fits [size] (the 16-px grid draws at 2x in 32 dp, 1x below).
 * Decorative unless [contentDescription] is set. Add, Update and Restore stay one-colour glyphs in the content colour.
 * [onSelection]: drawn on the selection fill (see [appIconVector]).
 */
@Composable
fun AppIcon(meaning: IconMeaning, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = AppIconSize.header, onSelection: Boolean = false) {
    val icon = appIconVector(meaning, onSelection = onSelection)
    if (gridFor(meaning) == null) PixelIcon(icon, contentDescription, modifier, size)
    else PixelImage(icon, targetDp = size, contentDescription = contentDescription, modifier = modifier)
}
