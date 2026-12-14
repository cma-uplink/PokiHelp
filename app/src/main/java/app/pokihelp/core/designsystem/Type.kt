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
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pokihelp.R

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) =
    Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

object PokiFonts {
    val DepartureMono = FontFamily(Font(R.font.departure_mono, FontWeight.Normal))
    val JetBrainsMono = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.jetbrains_mono, it) })
    val Inter = FontFamily(listOf(400, 600, 700).map { variable(R.font.inter, it) })
}

private const val Tnum = "tnum"

private fun departure(size: Int, lineHeight: Int = size) = TextStyle(
    fontFamily = PokiFonts.DepartureMono, fontSize = size.sp, lineHeight = lineHeight.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

private fun inter(w: Int, size: Int, lh: Int) = TextStyle(
    fontFamily = PokiFonts.Inter, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = lh.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

/**
 * HD type roles (spec H1 §1): [label] for buttons, chips, tabs, segmented, nav and badges; [eyebrow] for section headers
 * (callers show it in caps); [title] for top bar, sheet and screen headings; [headline] and [display]. Numbers, table and body unchanged.
 */
@Immutable
data class PokiTypography(
    val label: TextStyle, val eyebrow: TextStyle, val title: TextStyle, val headline: TextStyle, val display: TextStyle,
    val number22: TextStyle, val number44: TextStyle, val table14: TextStyle,
    val cardTitle: TextStyle, val bodyLarge: TextStyle, val body: TextStyle, val caption: TextStyle,
) {
    companion object {
        val Default = PokiTypography(
            label = departure(14, lineHeight = 16).copy(letterSpacing = 0.02.em),
            eyebrow = departure(13, lineHeight = 16).copy(letterSpacing = 0.08.em),
            title = inter(700, 22, 28), headline = inter(700, 28, 34), display = inter(700, 40, 46),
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

/** [PokiTypography.label]'s size at font 1.0. Label step-down lists are written in sp and divide by this. */
const val LabelSp = 14f

/** Largest font scale the chrome roles (label, eyebrow, title) follow; everything else keeps the full user scale. */
const val ChromeMaxFontScale = 1.15f

/** Factor on chrome sizes so chrome renders at min(fontScale, [max]): 1 at or below the cap, below 1 above it. */
fun chromeTextScale(fontScale: Float, max: Float = ChromeMaxFontScale): Float = minOf(fontScale, max) / fontScale

/** This style at [f] times its size and line height (used to step labels down when a word does not fit). */
fun TextStyle.scaledBy(f: Float): TextStyle = copy(fontSize = fontSize * f, lineHeight = lineHeight * f)

/** The chrome roles (label, eyebrow, title) scaled by [k] (see [chromeTextScale]); everything else is unchanged. */
fun PokiTypography.withChromeScale(k: Float): PokiTypography {
    if (k == 1f) return this
    fun TextStyle.k() = copy(fontSize = fontSize * k, lineHeight = lineHeight * k)
    return copy(label = label.k(), eyebrow = eyebrow.k(), title = title.k())
}

/** Top bar title fit (spec §1): the title, then Inter 700 18sp when it does not fit. */
val PokiTypography.titleSteps: List<TextStyle> get() = listOf(title, title.scaledBy(18f / 22f))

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
