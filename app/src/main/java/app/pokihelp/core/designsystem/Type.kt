package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pokihelp.R

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) =
    Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

object PokiFonts {
    val DepartureMono = FontFamily(Font(R.font.departure_mono, FontWeight.Normal))
    val JetBrainsMono = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.jetbrains_mono, it) })
    val Inter = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.inter, it) })
}

// Aligned digits. The bundled Inter applies it to digits only: stock Inter also widens spaces, hyphens and punctuation (InterTnumTest).
private const val Tnum = "tnum"

private fun departure(size: Int, lineHeight: Int = size) = TextStyle(
    fontFamily = PokiFonts.DepartureMono, fontSize = size.sp, lineHeight = lineHeight.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

private fun mono(w: Int, size: Int, lh: Int) = TextStyle(
    fontFamily = PokiFonts.JetBrainsMono, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = lh.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

private fun inter(w: Int, size: Int, lh: Int) = TextStyle(
    fontFamily = PokiFonts.Inter, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = lh.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

/**
 * HD type roles (spec H1 §1): [label] for buttons, chips, tabs, segmented, nav and badges; [eyebrow] for section headers
 * (callers show it in caps); [title] for top bar, sheet and screen headings; [headline] and [display].
 * Density pass: headings are Inter 600 (not 700) and one size step smaller. Numbers are one face, JetBrains Mono tnum:
 * [numberDense] 14sp and [numberHero] 24sp. Body stays 14sp.
 */
@Immutable
data class PokiTypography(
    val label: TextStyle, val eyebrow: TextStyle, val title: TextStyle, val headline: TextStyle, val display: TextStyle,
    val numberDense: TextStyle, val numberHero: TextStyle,
    val cardTitle: TextStyle, val bodyLarge: TextStyle, val body: TextStyle, val caption: TextStyle,
) {
    companion object {
        val Default = PokiTypography(
            label = departure(LabelSp.toInt(), lineHeight = 16).copy(letterSpacing = 0.01.em),
            eyebrow = departure(12, lineHeight = 16).copy(letterSpacing = 0.06.em),
            title = inter(600, TitleSp.toInt(), 24), headline = inter(600, 23, 28), display = inter(600, 30, 36),
            numberDense = mono(500, 14, 20), numberHero = mono(600, 24, 28),
            cardTitle = inter(600, 15, 20), bodyLarge = inter(400, 15, 22), body = inter(400, 14, 20),
            caption = inter(500, 12, 16),
        )
    }
}

/** [PokiTypography.label]'s size at font 1.0. Label step-down lists are written in sp and divide by this. */
const val LabelSp = 14f

/** Largest font scale the chrome roles (label, eyebrow, title) follow; everything else keeps the full user scale. */
const val ChromeMaxFontScale = 1.15f

/** Factor on chrome sizes so chrome renders at min(fontScale, [max]): 1 at or below the cap, below 1 above it. */
fun chromeTextScale(fontScale: Float, max: Float = ChromeMaxFontScale): Float = minOf(fontScale, max) / fontScale

/** This style at [f] times its size and line height (used to step labels down when a word does not fit). */
fun TextStyle.scaledBy(f: Float): TextStyle = copy(fontSize = fontSize * f, lineHeight = lineHeight * f)

/** The chrome roles (label, title) scaled by [k] (see [chromeTextScale]); the eyebrow has its own cap ([eyebrowStyle]). */
fun PokiTypography.withChromeScale(k: Float): PokiTypography {
    if (k == 1f) return this
    fun TextStyle.k() = copy(fontSize = fontSize * k, lineHeight = lineHeight * k)
    return copy(label = label.k(), title = title.k())
}

/** Largest font scale the eyebrow follows: section headers grow with the setting, but stop here. */
const val EyebrowMaxFontScale = 1.3f

/**
 * [base] (the unscaled eyebrow) so it renders at min(fontScale, 1.3) times its size. Above the chrome cap (1.15) the pixel
 * face is too rough to read at that size, so it becomes Inter 600; callers already pass caps.
 */
fun eyebrowStyle(fontScale: Float, base: TextStyle): TextStyle {
    val scaled = base.scaledBy(chromeTextScale(fontScale, EyebrowMaxFontScale))
    return if (fontScale <= ChromeMaxFontScale) scaled
    else scaled.copy(fontFamily = PokiFonts.Inter, fontWeight = FontWeight.SemiBold)
}

/**
 * A tab's text and style at [fontScale] from [base], the unscaled label (spec F3): tabs follow the scale to 1.3x like the
 * eyebrow. At or below 1.15x it is the pixel face as written; above, the pixel face is too rough, so Inter 600 caps.
 */
fun tabLabel(fontScale: Float, base: TextStyle, text: String): Pair<String, TextStyle> =
    if (fontScale <= ChromeMaxFontScale) text to eyebrowStyle(fontScale, base.forLabel(text))
    else text.uppercase() to eyebrowStyle(fontScale, base).copy(letterSpacing = TextUnit.Unspecified)

/** The eyebrow for the current font scale. */
val PokiTypography.eyebrowNow: TextStyle @Composable get() = eyebrowStyle(LocalDensity.current.fontScale, eyebrow)

/** [eyebrowStyle] for [text] (as drawn, caps): Inter when it is too long for the pixel face (see [fitsPixelLabel]), e.g. folder names. */
fun eyebrowStyleFor(fontScale: Float, base: TextStyle, text: String): TextStyle = eyebrowStyle(fontScale, base.forLabel(text))

/** The eyebrow for [text] at the current font scale; long or user-entered text falls back to Inter. */
@Composable
fun PokiTypography.eyebrowNow(text: String): TextStyle = eyebrowStyleFor(LocalDensity.current.fontScale, eyebrow, text)

/** Pixel labels are for short words only (F3): at most 14 characters and 2 words ("·" and bare numbers are not words). Names and sentences use Inter. */
fun fitsPixelLabel(text: String): Boolean {
    val t = text.trim()
    return t.length <= 14 && t.split(' ').count { it.isNotEmpty() && it != "·" && !it.all(Char::isDigit) } <= 2
}

/** This label style for [text]: unchanged when it fits the pixel font, else Inter 600 at the same size (Inter's own spacing, not the pixel tracking). */
fun TextStyle.forLabel(text: String): TextStyle =
    if (fitsPixelLabel(text)) this else copy(fontFamily = PokiFonts.Inter, fontWeight = FontWeight.SemiBold, letterSpacing = TextUnit.Unspecified)

/** [PokiTypography.title]'s size at font 1.0; title step-downs are written in sp and divide by this. */
const val TitleSp = 19f

/** Top bar title fit (spec §1): the title, then Inter 600 16sp when it does not fit. */
val PokiTypography.titleSteps: List<TextStyle> get() = listOf(title, title.scaledBy(16f / TitleSp))

val LocalPokiTypography = staticCompositionLocalOf { PokiTypography.Default }

val MaterialTheme.pokiType: PokiTypography @Composable get() = LocalPokiTypography.current

/** The M3 scale remapped to the HD roles; Theme.kt passes this to MaterialTheme. */
// lazy: PokiTypography.Default and this file's helpers initialise each other; eager init NPEs.
val PokiM3Typography: Typography by lazy { pokiM3Typography(PokiTypography.Default) }

fun pokiM3Typography(p: PokiTypography): Typography =
    Typography(
        displayLarge = p.display, displayMedium = p.headline, displaySmall = p.headline,
        headlineLarge = p.headline, headlineMedium = p.title, headlineSmall = p.title,
        titleLarge = p.title, titleMedium = p.cardTitle, titleSmall = p.label,
        bodyLarge = p.bodyLarge, bodyMedium = p.body, bodySmall = p.caption,
        labelLarge = p.label, labelMedium = p.label, labelSmall = p.label,
    )

/** JetBrains Mono, tabular, for every stat and number; merged into existing styles for the font only. */
val NumberStyle = TextStyle(fontFamily = PokiFonts.JetBrainsMono, fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None)
