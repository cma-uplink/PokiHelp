package app.pokihelp.core.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypographyTest {
    private val poki = PokiTypography.Default
    private val pokiStyles = mapOf(
        "pixel16" to poki.pixel16, "pixel24" to poki.pixel24, "pixel24Bold" to poki.pixel24Bold,
        "pixel32Bold" to poki.pixel32Bold, "pixel48" to poki.pixel48, "number22" to poki.number22,
        "number44" to poki.number44, "table14" to poki.table14, "cardTitle" to poki.cardTitle,
        "bodyLarge" to poki.bodyLarge, "body" to poki.body, "caption" to poki.caption,
    )
    private val m3 = PokiM3Typography.let {
        mapOf(
            "displayLarge" to it.displayLarge, "displayMedium" to it.displayMedium, "displaySmall" to it.displaySmall,
            "headlineLarge" to it.headlineLarge, "headlineMedium" to it.headlineMedium, "headlineSmall" to it.headlineSmall,
            "titleLarge" to it.titleLarge, "titleMedium" to it.titleMedium, "titleSmall" to it.titleSmall,
            "bodyLarge" to it.bodyLarge, "bodyMedium" to it.bodyMedium, "bodySmall" to it.bodySmall,
            "labelLarge" to it.labelLarge, "labelMedium" to it.labelMedium, "labelSmall" to it.labelSmall,
        )
    }

    private fun check(all: Map<String, TextStyle>) {
        for ((name, s) in all) {
            val size = s.fontSize.value
            when (s.fontFamily) {
                PokiFonts.Silkscreen -> {
                    assertTrue("$name size $size", size in setOf(16f, 24f, 32f, 48f))
                    // line height equals size; titles at 24 use 32
                    assertTrue("$name lh ${s.lineHeight.value}", s.lineHeight.value == size || (size == 24f && s.lineHeight.value == 32f))
                }
                PokiFonts.DepartureMono -> {
                    assertTrue("$name size $size", size in setOf(22f, 44f))
                    assertEquals("$name lh", size, s.lineHeight.value)
                }
                else -> assertTrue("$name has no family", s.fontFamily != null && s.fontFamily != FontFamily.Default)
            }
        }
    }

    @Test fun pokiTypographyUsesOnlyPixelGridSizes() = check(pokiStyles)
    @Test fun m3TypographyUsesOnlyPixelGridSizes() = check(m3)

    @Test fun handoffTextSizes() {
        assertEquals(14f, poki.table14.fontSize.value); assertEquals(20f, poki.table14.lineHeight.value)
        assertEquals(17f, poki.cardTitle.fontSize.value); assertEquals(24f, poki.cardTitle.lineHeight.value)
        assertEquals(14f, poki.body.fontSize.value); assertEquals(20f, poki.body.lineHeight.value)
        assertEquals(12f, poki.caption.fontSize.value); assertEquals(16f, poki.caption.lineHeight.value)
        assertEquals("tnum", poki.table14.fontFeatureSettings)
    }

    @Test fun titleMediumIsInterCardTitleAndTitleSmallStaysPixel() {
        assertEquals(poki.cardTitle, PokiM3Typography.titleMedium)
        assertEquals(poki.pixel16, PokiM3Typography.titleSmall)
    }
}
