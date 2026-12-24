package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import app.pokihelp.core.designsystem.KeyedCache

/**
 * Text measuring shared by every list row (item 4 of 0.20): one [measurer] and one width cache, so a row measures only the
 * words no row before it measured. Provided once at the theme root ([ProvideRowMetrics]); a row outside it makes its own.
 */
@Stable
class RowMetrics internal constructor(
    internal val measurer: TextMeasurer?,
    private val widthPx: (text: String, style: TextStyle, density: Density) -> Int,
) {
    private val widths = KeyedCache<WidthKey, Int>(WIDTH_CACHE)

    /** The one-line width of [text] in [style] at [density], in px; measured once per text, style and density. */
    internal fun width(text: String, style: TextStyle, density: Density): Int =
        widths.get(WidthKey(text, style, density.density, density.fontScale)) { widthPx(text, style, density) }

    private data class WidthKey(val text: String, val style: TextStyle, val density: Float, val fontScale: Float)

    internal companion object {
        /** Names, their words, numbers and value labels of a few screens of rows. */
        const val WIDTH_CACHE = 1024

        /** Metrics over any width function: the tests' stand-in for the text measurer. */
        fun of(widthPx: (String, TextStyle, Density) -> Int) = RowMetrics(null, widthPx)
    }
}

/** The shared [RowMetrics]; null outside [ProvideRowMetrics]. */
val LocalRowMetrics = staticCompositionLocalOf<RowMetrics?> { null }

@Composable
private fun rememberRowMetrics(): RowMetrics {
    // No layout cache of its own: the width cache keeps the only answer a row needs, and it is far smaller.
    val measurer = rememberTextMeasurer(cacheSize = 0)
    return remember(measurer) {
        RowMetrics(measurer) { text, style, density -> measurer.measure(text, style, softWrap = false, maxLines = 1, density = density).size.width }
    }
}

/** Gives every row below one shared [RowMetrics]. */
@Composable
fun ProvideRowMetrics(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalRowMetrics provides rememberRowMetrics(), content = content)

/** The provided [RowMetrics], or this caller's own outside a provider (a preview without the theme). */
@Composable
internal fun rowMetrics(): RowMetrics = LocalRowMetrics.current ?: rememberRowMetrics()
