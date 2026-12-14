package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.pokihelp.R

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) =
    Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

object PokiFonts {
    val Silkscreen = FontFamily(
        Font(R.font.silkscreen_regular, FontWeight.Normal),
        Font(R.font.silkscreen_bold, FontWeight.Bold),
    )
    val DepartureMono = FontFamily(Font(R.font.departure_mono, FontWeight.Normal))
    val JetBrainsMono = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.jetbrains_mono, it) })
    val Inter = FontFamily(listOf(400, 600, 700).map { variable(R.font.inter, it) })
}

private const val Tnum = "tnum"

private fun silk(size: Int, bold: Boolean = false, lineHeight: Int = size) = TextStyle(
    fontFamily = PokiFonts.Silkscreen, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size.sp, lineHeight = lineHeight.sp, fontSynthesis = FontSynthesis.None,
)

private fun departure(size: Int) = TextStyle(
    fontFamily = PokiFonts.DepartureMono, fontSize = size.sp, lineHeight = size.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

private fun inter(w: Int, size: Int, lh: Int) = TextStyle(
    fontFamily = PokiFonts.Inter, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = lh.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

@Immutable
data class PokiTypography(
    val pixel16: TextStyle, val pixel24: TextStyle, val pixel24Bold: TextStyle, val pixel32Bold: TextStyle,
    val pixel48: TextStyle, val number22: TextStyle, val number44: TextStyle, val table14: TextStyle,
    val cardTitle: TextStyle, val bodyLarge: TextStyle, val body: TextStyle, val caption: TextStyle,
) {
    companion object {
        val Default = PokiTypography(
            pixel16 = silk(16), pixel24 = silk(24), pixel24Bold = silk(24, bold = true, lineHeight = 32),
            pixel32Bold = silk(32, bold = true), pixel48 = silk(48),
            number22 = departure(22), number44 = departure(44),
            table14 = TextStyle(
                fontFamily = PokiFonts.JetBrainsMono, fontSize = 14.sp, lineHeight = 20.sp,
                fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
            ),
            cardTitle = inter(700, 17, 24), bodyLarge = inter(400, 16, 24), body = inter(400, 14, 20),
            caption = inter(600, 12, 16),
        )
    }
}

/** Largest font scale the pixel-font chrome follows; body copy (Inter, JetBrains Mono, Departure Mono) keeps the full user scale. */
const val ChromeMaxFontScale = 1.15f

/** Factor on Silkscreen sizes so chrome renders at min(fontScale, [max]): 1 at or below the cap, below 1 above it. */
fun chromeTextScale(fontScale: Float, max: Float = ChromeMaxFontScale): Float = minOf(fontScale, max) / fontScale

/** This style at [f] times its size and line height (used to step pixel labels down when a word does not fit). */
fun TextStyle.scaledBy(f: Float): TextStyle = copy(fontSize = fontSize * f, lineHeight = lineHeight * f)

/** The Silkscreen chrome styles scaled by [k] (see [chromeTextScale]); everything else is unchanged. */
fun PokiTypography.withChromeScale(k: Float): PokiTypography {
    if (k == 1f) return this
    fun TextStyle.k() = copy(fontSize = fontSize * k, lineHeight = lineHeight * k)
    return copy(pixel16 = pixel16.k(), pixel24 = pixel24.k(), pixel24Bold = pixel24Bold.k(), pixel32Bold = pixel32Bold.k(), pixel48 = pixel48.k())
}

val LocalPokiTypography = staticCompositionLocalOf { PokiTypography.Default }

val MaterialTheme.pokiType: PokiTypography @Composable get() = LocalPokiTypography.current

/** The M3 scale remapped to the pixel fonts; Theme.kt passes this to MaterialTheme. */
// lazy: PokiTypography.Default and this file's helpers initialise each other; eager init NPEs.
val PokiM3Typography: Typography by lazy { pokiM3Typography(PokiTypography.Default) }

fun pokiM3Typography(p: PokiTypography): Typography =
    Typography(
        displayLarge = p.pixel48, displayMedium = p.pixel32Bold, displaySmall = p.pixel32Bold,
        headlineLarge = p.pixel32Bold, headlineMedium = p.pixel24Bold, headlineSmall = p.pixel24,
        titleLarge = p.pixel24Bold, titleMedium = p.cardTitle, titleSmall = p.pixel16,
        bodyLarge = p.bodyLarge, bodyMedium = p.body, bodySmall = p.caption,
        labelLarge = p.pixel16, labelMedium = p.pixel16, labelSmall = p.pixel16,
    )

/** JetBrains Mono, tabular, for every stat and number; merged into existing styles for the font only. */
val NumberStyle = TextStyle(fontFamily = PokiFonts.JetBrainsMono, fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None)
