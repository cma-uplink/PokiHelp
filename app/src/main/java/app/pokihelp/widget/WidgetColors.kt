package app.pokihelp.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.designsystem.spriteFrameFill

/** The app palette's light and dark pairs, followed by the system theme: Glance can't read the app's own. No gold: the widget has no main button. */
internal object WidgetColors {
    val text = pair(PokiLightColors.onSurface, PokiDarkColors.onSurface)
    val muted = pair(PokiLightColors.onSurfaceVariant, PokiDarkColors.onSurfaceVariant)
    /** The edge round a picture's tile. */
    val edge = pair(PokiLightColors.outline, PokiDarkColors.outline)
    val good = pair(PokiLightExtended.success, PokiDarkExtended.success)
    val problem = pair(PokiLightColors.error, PokiDarkColors.error)
    val watch = pair(PokiLightExtended.warning, PokiDarkExtended.warning)

    /** A picture tile's fill for [type], and the strip of the type's own colour at its foot. */
    fun tile(type: String) = pair(spriteFrameFill(type, false), spriteFrameFill(type, true))
    fun strip(type: String) = pair(pokiTypeColors(false)[type].chip, pokiTypeColors(true)[type].chip)

    private fun pair(day: Color, night: Color) = ColorProvider(day = day, night = night)
}
