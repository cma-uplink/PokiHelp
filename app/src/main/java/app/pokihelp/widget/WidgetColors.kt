package app.pokihelp.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider

/** The app palette's light and dark pairs (core/designsystem/Color.kt), followed by the system theme: Glance can't read the app's own. */
internal object WidgetColors {
    val bg = ColorProvider(day = Color(0xFFFBF6EA), night = Color(0xFF0C0D26))
    val row = ColorProvider(day = Color(0xFFE8DCC2), night = Color(0xFF282D58))
    val text = ColorProvider(day = Color(0xFF2A1F35), night = Color(0xFFF6EEDA))
    val muted = ColorProvider(day = Color(0xFF5A4C62), night = Color(0xFFCACDEB))
    val accent = ColorProvider(day = Color(0xFF8F4400), night = Color(0xFFFFC83D))
}
