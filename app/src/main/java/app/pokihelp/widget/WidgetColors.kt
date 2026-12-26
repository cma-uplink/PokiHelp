package app.pokihelp.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider

/**
 * The app palette's light and dark pairs (core/designsystem/Color.kt), followed by the system theme: Glance can't read the app's own.
 * Wave 2 item 10, the new look: the card fill with an ink edge (res/drawable widget_bg), ink words, hairline rows (outlineVariant),
 * and the selection look (inverse surface: ink by day, cream by night) on the format pill. No gold: the widget has no main button.
 */
internal object WidgetColors {
    val bg = ColorProvider(day = Color(0xFFFFFDF7), night = Color(0xFF1A1D40))
    val text = ColorProvider(day = Color(0xFF2A1F35), night = Color(0xFFF6EEDA))
    val muted = ColorProvider(day = Color(0xFF5A4C62), night = Color(0xFFCACDEB))
    /** The hairline between rows and above the footer (outlineVariant). */
    val rule = ColorProvider(day = Color(0xFFC4B48E), night = Color(0xFF4A5190))
    /** The selected look (MaterialTheme.selection): the format pill's fill and words. */
    val selectionFill = ColorProvider(day = Color(0xFF2A1F35), night = Color(0xFFF6EEDA))
    val selectionText = ColorProvider(day = Color(0xFFFBF6EA), night = Color(0xFF0C0D26))
}
