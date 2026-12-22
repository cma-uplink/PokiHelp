package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import app.pokihelp.core.domain.damage.VerdictKind
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * One step of a named scale: the fill and the ink that reads on it (4.5:1, tested). [band] is the hero card's leading band,
 * which sits on `surfaceContainer`, not the card fill, so it gets its own shade where the fill would vanish there (3:1, tested).
 */
@Immutable
data class ScaleStep(val fill: Color, val ink: Color, val band: Color = fill)

/** How soon a damage line KOs. Red is strongest, then amber, then a quiet sand; Safe is green. */
enum class KoBand { OHKO, TWO_HKO, THREE_PLUS, SURVIVES }

/** How sure a guess is. Dots and word say it without colour. */
enum class Confidence(val dots: String, val word: String) {
    VERY_LIKELY("●●●", "very likely"), LIKELY("●●○", "likely"), MAYBE("●○○", "maybe"), UNLIKELY("○○○", "unlikely"),
}

/** Judged on the shown (rounded) percent, so a guess that reads "85%" is never "likely". [p] is 0..1. */
fun confidenceOf(p: Double): Confidence {
    val shown = (p * 100).roundToInt()
    return when {
        shown >= 85 -> Confidence.VERY_LIKELY
        shown >= 60 -> Confidence.LIKELY
        shown >= 35 -> Confidence.MAYBE
        else -> Confidence.UNLIKELY
    }
}

/** [hits] is how many uses the KO takes, when the caller knows; without it a sure or chance KO counts as two. */
fun koBandOf(kind: VerdictKind, hits: Int? = null): KoBand = when (kind) {
    VerdictKind.OHKO -> KoBand.OHKO
    VerdictKind.SURVIVES -> KoBand.SURVIVES
    VerdictKind.GUARANTEED, VerdictKind.CHANCE -> if ((hits ?: 2) <= 2) KoBand.TWO_HKO else KoBand.THREE_PLUS
}

private fun step(fill: Long, ink: Long, band: Long = fill) = ScaleStep(Color(fill), Color(ink), Color(band))

// Strongest step is the most saturated and the one that stands out most from the card, in both themes.
private val LightKo = mapOf(
    KoBand.OHKO to step(0xFFB42318, 0xFFFFF9EC),
    KoBand.TWO_HKO to step(0xFFE9C46A, 0xFF3A2900, band = 0xFF9E6A1A),
    KoBand.THREE_PLUS to step(0xFFF1E6C8, 0xFF3A2900, band = 0xFF8A7A55),
    KoBand.SURVIVES to step(0xFFB6EBC1, 0xFF08300F, band = 0xFF2E7D44),
)
private val DarkKo = mapOf(
    KoBand.OHKO to step(0xFFFF7466, 0xFF2B0402),
    KoBand.TWO_HKO to step(0xFF57440B, 0xFFFFEFB5, band = 0xFFB0842C),
    KoBand.THREE_PLUS to step(0xFF4A4224, 0xFFF2EAC8, band = 0xFF8C7E4E),
    KoBand.SURVIVES to step(0xFF17502A, 0xFFCFF7D7, band = 0xFF3F9A57),
)

private val LightMultiplier = mapOf(
    4.0 to step(0xFFB42318, 0xFFFFF9EC),
    2.0 to step(0xFFE9A39A, 0xFF410603),
    1.0 to ScaleStep(Color(0xFFFFFDF7), PokiLightColors.onSurfaceVariant),
    0.5 to step(0xFFB6EBC1, 0xFF08300F),
    0.25 to step(0xFF1C6E31, 0xFFFFF9EC),
    0.0 to ScaleStep(PokiLightColors.inverseSurface, PokiLightColors.inverseOnSurface),
)
private val DarkMultiplier = mapOf(
    4.0 to step(0xFFFF7466, 0xFF2B0402),
    2.0 to step(0xFF621A14, 0xFFFFDAD4),
    1.0 to ScaleStep(Color(0xFF1A1D40), PokiDarkColors.onSurfaceVariant),
    0.5 to step(0xFF17502A, 0xFFCFF7D7),
    0.25 to step(0xFF62E080, 0xFF062B10),
    0.0 to ScaleStep(PokiDarkColors.inverseSurface, PokiDarkColors.inverseOnSurface),
)

enum class SpeedOutcome { FASTER, TIE, SLOWER }

private val LightSpeed = mapOf(
    SpeedOutcome.FASTER to step(0xFFB6EBC1, 0xFF08300F),
    SpeedOutcome.TIE to step(0xFFFFE07D, 0xFF3A2900),
    SpeedOutcome.SLOWER to step(0xFFFFC7BF, 0xFF410603),
)
private val DarkSpeed = mapOf(
    SpeedOutcome.FASTER to step(0xFF17502A, 0xFFCFF7D7),
    SpeedOutcome.TIE to step(0xFF57440B, 0xFFFFEFB5),
    SpeedOutcome.SLOWER to step(0xFF621A14, 0xFFFFDAD4),
)

fun koScale(dark: Boolean): Map<KoBand, ScaleStep> = if (dark) DarkKo else LightKo
/** Keys 4.0, 2.0, 1.0, 0.5, 0.25, 0.0. */
fun multiplierScale(dark: Boolean): Map<Double, ScaleStep> = if (dark) DarkMultiplier else LightMultiplier
fun speedScale(dark: Boolean): Map<SpeedOutcome, ScaleStep> = if (dark) DarkSpeed else LightSpeed

/** The key of [multiplierScale] a damage multiplier falls in (same cut points the badge always used). */
fun multiplierKey(m: Double): Double = when {
    m == 0.0 -> 0.0
    m < 0.5 -> 0.25
    m < 1.0 -> 0.5
    m == 1.0 -> 1.0
    m <= 2.0 -> 2.0
    else -> 4.0
}

/** "▲ +5.8", "▼ −0.6" (U+2212), "0.0" when it rounds to nothing. */
fun deltaText(d: Double): String {
    if (abs(d) < 0.05) return "0.0"
    val n = String.format(Locale.ROOT, "%.1f", abs(d))
    return if (d > 0) "▲ +$n" else "▼ \u2212$n"
}

/** "100%", "34.8%": one decimal only below 100, and never "100.0%" for a value short of it. */
fun percentText(p: Double): String {
    if (p >= 100.0) return "100%"
    val n = String.format(Locale.ROOT, "%.1f", p)
    return if (n == "100.0") "99.9%" else "$n%"
}

// One violet-grey ramp for base stats, so a bar never reads as a type. Pale to deep in light, dim to bright in night.
private val LightBands = listOf(0xFFD9CFE0, 0xFFB3A1C4, 0xFF8A72A3, 0xFF5E4780, 0xFF35224F).map(::Color)
private val DarkBands = listOf(0xFF5A5F8A, 0xFF7479AE, 0xFF98A0D6, 0xFFBCC3F0, 0xFFE4E8FF).map(::Color)

/** 5 bands: under 30, 30-59, 60-89, 90-119, 120 and up. */
fun statBand(base: Int, dark: Boolean = false): Color {
    val i = when {
        base < 30 -> 0
        base < 60 -> 1
        base < 90 -> 2
        base < 120 -> 3
        else -> 4
    }
    return (if (dark) DarkBands else LightBands)[i]
}

/** The scales for the theme in use. */
@Immutable
class PokiScales(val ko: Map<KoBand, ScaleStep>, val multiplier: Map<Double, ScaleStep>, val speed: Map<SpeedOutcome, ScaleStep>, val dark: Boolean) {
    fun statBand(base: Int): Color = statBand(base, dark)
}

private val LightScales = PokiScales(LightKo, LightMultiplier, LightSpeed, dark = false)
private val DarkScales = PokiScales(DarkKo, DarkMultiplier, DarkSpeed, dark = true)

val MaterialTheme.scales: PokiScales @Composable get() = if (LocalPokiExtendedColors.current == PokiDarkExtended) DarkScales else LightScales
