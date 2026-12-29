package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pokihelp.R

/**
 * Body and numbers use the phone's own fonts (nothing third-party is bundled); only the pixel face is ours. UI audit A2
 * (2026-12-25): numbers are the body face with tabular figures, not monospace, so a decimal point is not as wide as a digit
 * ("+0.8", not "+0 . 8") while columns of digits still line up.
 */
object AppFont {
    val Pixel = FontFamily(Font(R.font.app_pixel, FontWeight.Normal))
    val Numbers: FontFamily = FontFamily.Default
    val Body: FontFamily = FontFamily.Default
}

// Aligned digits (see NumberStyleTest). The phone's body font keeps tnum on digits; Monospace is fixed-width anyway.
private const val Tnum = "tnum"

/** A line is as high as its line height says, a single one too: Compose otherwise trims the first and the last line of a text. */
private val FullLines = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun departure(size: Int, lineHeight: Int = size) = TextStyle(
    fontFamily = AppFont.Pixel, fontSize = size.sp, lineHeight = lineHeight.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None, lineHeightStyle = FullLines,
)

private fun mono(w: Int, size: Int, lh: Int) = TextStyle(
    fontFamily = AppFont.Numbers, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = lh.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None, lineHeightStyle = FullLines,
)

private fun bodyFace(w: Int, size: Int, lh: Int) = TextStyle(
    fontFamily = AppFont.Body, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = lh.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None, lineHeightStyle = FullLines,
)

/**
 * Owner's type choice (2026-12-22): false (version A) keeps the pixel face only on [PokiTypography.pixelTag] (nav labels, type
 * chips); label (buttons, badges), tag (tabs, segments, chips, since UI audit A2) and eyebrow (section headers) are the body
 * face 600. true (version B) keeps the pixel face on label and eyebrow too. Both versions use the same reduced sizes.
 */
const val PixelChrome = false

/**
 * HD type roles (spec H1 §1): [label] for buttons, badges and short labels; [tag] for control labels (tabs, segmented controls,
 * chips; UI audit A2: the body face 600 with tabular figures); [pixelTag] for the chrome that stays in the pixel face (bottom-nav
 * labels, type chips); [eyebrow] for section headers (callers show it in caps); [title] for top bar, sheet and
 * screen headings; [headline] and [display]. Type scale pass (2026-12-22): every role one step smaller than the density pass,
 * headings the body face 600. Numbers are one face, the body face with tabular figures: [numberDense] 13sp, [numberMid] 18sp
 * and [numberHero] 24sp. Body is 13sp.
 */
@Immutable
data class PokiTypography(
    val label: TextStyle, val tag: TextStyle, val eyebrow: TextStyle, val title: TextStyle, val headline: TextStyle, val display: TextStyle,
    val numberDense: TextStyle, val numberHero: TextStyle, val numberMid: TextStyle,
    /** Long-text pages (Terms, Privacy): body 14/20 and heading 16/20. */
    val textBody: TextStyle, val textHeading: TextStyle,
    val cardTitle: TextStyle, val bodyLarge: TextStyle, val body: TextStyle, val caption: TextStyle,
    /** The pixel face at the tag size (13/15, slight tracking): bottom-nav labels and type chips only (UI audit A2). */
    val pixelTag: TextStyle = departure(LabelSp.toInt(), lineHeight = 15).copy(letterSpacing = 0.01.em),
    /** One pixel letter as high as the number beside it: a grade next to its score. */
    val pixelLetter: TextStyle = departure(22),
    /** Machine text such as a crash log: the phone's own monospace, 12/18. */
    val log: TextStyle = bodyFace(400, 12, 18).copy(fontFamily = FontFamily.Monospace),
) {
    companion object {
        private val pixelLabel = departure(LabelSp.toInt(), lineHeight = 15).copy(letterSpacing = 0.01.em)

        val Default = PokiTypography(
            label = if (PixelChrome) pixelLabel else bodyFace(600, LabelSp.toInt(), 15),
            tag = bodyFace(600, LabelSp.toInt(), 15),
            eyebrow = if (PixelChrome) departure(11, lineHeight = 14).copy(letterSpacing = 0.06.em)
            else bodyFace(600, 11, 14).copy(letterSpacing = 0.04.em),
            title = bodyFace(600, TitleSp.toInt(), 22), headline = bodyFace(600, 20, 24), display = bodyFace(600, 26, 32),
            numberDense = mono(500, 13, 18), numberHero = mono(600, 24, 28), numberMid = mono(600, 18, 22),
            textBody = bodyFace(400, 14, 20), textHeading = bodyFace(600, 16, 20),
            cardTitle = bodyFace(600, 14, 18), bodyLarge = bodyFace(400, 14, 20), body = bodyFace(400, 13, 18),
            caption = bodyFace(500, 11, 14),
            pixelTag = pixelLabel,
        )
    }
}

/** The title one step down (16/20): a tab's own headline and the answer in a sheet, under the screen's title. */
val PokiTypography.midTitle: TextStyle get() = title.scaledBy(16f / 18f).copy(lineHeight = title.lineHeight * (20f / 22f))

/** [PokiTypography.label]'s and [PokiTypography.tag]'s size at font 1.0. Label step-down lists are written in sp and divide by this. */
const val LabelSp = 13f

/** Largest font scale the chrome roles (label, tag, title) follow, the design's largest; everything else keeps the full user scale. */
const val ChromeMaxFontScale = 1.3f

/** Past this font scale the taller sizes of the design's 1.3 column apply. */
const val LargeTextFrom = 1.15f

/** True when the phone's text is larger than [LargeTextFrom]: single-line bars, labels and rows then take their taller sizes (the design's 1.3 column). */
@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale > LargeTextFrom

/** Factor on chrome sizes so chrome renders at min(fontScale, [max]): 1 at or below the cap, below 1 above it. */
fun chromeTextScale(fontScale: Float, max: Float = ChromeMaxFontScale): Float = minOf(fontScale, max) / fontScale

/** This style at [f] times its size and line height (used to step labels down when a word does not fit). */
fun TextStyle.scaledBy(f: Float): TextStyle = copy(fontSize = fontSize * f, lineHeight = lineHeight * f)

/** The chrome roles (label, tag, pixelTag, title) scaled by [k] (see [chromeTextScale]); the eyebrow has its own cap ([eyebrowStyle]). */
fun PokiTypography.withChromeScale(k: Float): PokiTypography {
    if (k == 1f) return this
    fun TextStyle.k() = copy(fontSize = fontSize * k, lineHeight = lineHeight * k)
    return copy(label = label.k(), tag = tag.k(), title = title.k(), pixelTag = pixelTag.k())
}

/** Largest font scale the eyebrow follows: section headers grow with the setting, but stop here. */
const val EyebrowMaxFontScale = 1.3f

/**
 * [base] (the unscaled eyebrow) so it renders at min(fontScale, 1.3) times its size. Above [LargeTextFrom] the pixel
 * face is too rough to read at that size, so it becomes the body face 600; callers already pass caps. With [PixelChrome]
 * off the eyebrow is the body face at every scale.
 */
fun eyebrowStyle(fontScale: Float, base: TextStyle): TextStyle {
    val scaled = base.scaledBy(chromeTextScale(fontScale, EyebrowMaxFontScale))
    return if (fontScale <= LargeTextFrom) scaled
    else scaled.copy(fontFamily = AppFont.Body, fontWeight = FontWeight.SemiBold)
}

/**
 * A tab's text and style at [fontScale] from [base], the unscaled tag (spec F3): tabs follow the scale to 1.3x like the
 * eyebrow. The body-face tag (UI audit A2) shows the words as written at every scale. A pixel-face [base]: at or below 1.15x
 * the pixel face as written; above, the pixel face is too rough, so Inter 600 caps.
 */
fun tabLabel(fontScale: Float, base: TextStyle, text: String, groupPixel: Boolean? = null): Pair<String, TextStyle> = when {
    base.fontFamily != AppFont.Pixel -> text to eyebrowStyle(fontScale, base)
    fontScale <= LargeTextFrom -> text to eyebrowStyle(fontScale, base.forLabel(text, groupPixel))
    else -> text.uppercase() to eyebrowStyle(fontScale, base).copy(letterSpacing = TextUnit.Unspecified)
}

/** The eyebrow for the current font scale. */
val PokiTypography.eyebrowNow: TextStyle @Composable get() = eyebrowStyle(LocalDensity.current.fontScale, eyebrow)

/** [eyebrowStyle] for [text] (as drawn, caps): the body face when it is too long for the pixel face (see [fitsPixelLabel]), e.g. folder names. */
fun eyebrowStyleFor(fontScale: Float, base: TextStyle, text: String): TextStyle = eyebrowStyle(fontScale, base.forLabel(text))

/** The eyebrow for [text] at the current font scale; long or user-entered text falls back to the body face. */
@Composable
fun PokiTypography.eyebrowNow(text: String): TextStyle = eyebrowStyleFor(LocalDensity.current.fontScale, eyebrow, text)

/** Pixel labels are for short words only (F3): at most 14 characters and 2 words ("·" and bare numbers are not words). Names and sentences use the body face. */
fun fitsPixelLabel(text: String): Boolean {
    val t = text.trim()
    return t.length <= 14 && t.split(' ').count { it.isNotEmpty() && it != "·" && !it.all(Char::isDigit) } <= 2
}

/** This label style for [text]: unchanged when it fits the pixel font (or is not the pixel face), else the body face 600 at the same size (the body face's own spacing, not the pixel tracking). */
fun TextStyle.forLabel(text: String): TextStyle =
    if (fontFamily != AppFont.Pixel || fitsPixelLabel(text)) this else copy(fontFamily = AppFont.Body, fontWeight = FontWeight.SemiBold, letterSpacing = TextUnit.Unspecified)

/**
 * One face per group (owner ruling, final gate): a chip row, segmented control or tab row is never mixed. The pixel face only
 * when every label in it fits ([fitsPixelLabel]); if one needs the body face, the whole group uses it.
 */
fun labelsFitPixel(labels: Iterable<String>): Boolean = labels.all(::fitsPixelLabel)

/** [forLabel] for one label of a group: [groupPixel] (from [labelsFitPixel]) decides for the whole group; null decides by [text] alone. */
fun TextStyle.forLabel(text: String, groupPixel: Boolean?): TextStyle = when {
    groupPixel == null -> forLabel(text)
    groupPixel || fontFamily != AppFont.Pixel -> this
    else -> copy(fontFamily = AppFont.Body, fontWeight = FontWeight.SemiBold, letterSpacing = TextUnit.Unspecified)
}

/** [PokiTypography.title]'s size at font 1.0; title step-downs are written in sp and divide by this. */
const val TitleSp = 18f

/** Top bar title fit (spec §1): the title, then the body face 600 15sp when it does not fit. */
val PokiTypography.titleSteps: List<TextStyle> get() = listOf(title, title.scaledBy(15f / TitleSp))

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

/** The body face with tabular figures, for every stat and number; merged into existing styles for the font only. */
val NumberStyle = TextStyle(fontFamily = AppFont.Numbers, fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None)
