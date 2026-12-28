package app.pokihelp.core.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.io.File
import androidx.compose.ui.unit.TextUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TypographyTest {
    private val poki = PokiTypography.Default
    private val pokiStyles = mapOf(
        "label" to poki.label, "tag" to poki.tag, "pixelTag" to poki.pixelTag, "eyebrow" to poki.eyebrow, "title" to poki.title, "headline" to poki.headline,
        "display" to poki.display, "numberDense" to poki.numberDense, "numberHero" to poki.numberHero, "numberMid" to poki.numberMid,
        "textBody" to poki.textBody, "textHeading" to poki.textHeading,
        "cardTitle" to poki.cardTitle, "bodyLarge" to poki.bodyLarge, "body" to poki.body, "caption" to poki.caption,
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

    /** Departure Mono only at the HD label sizes (13/15 tag and label, 11/14 eyebrow); the rest is Inter or JetBrains Mono. */
    private fun check(all: Map<String, TextStyle>) {
        for ((name, s) in all) {
            val size = s.fontSize.value
            val lh = s.lineHeight.value
            when (s.fontFamily) {
                AppFont.Pixel -> when (size) {
                    11f -> assertEquals("$name lh", 14f, lh)
                    13f -> assertEquals("$name lh", 15f, lh)
                    else -> fail("$name: Departure Mono at ${size}sp")
                }
                AppFont.Body, AppFont.Numbers -> assertTrue("$name lh $lh < size $size", lh >= size)
                else -> fail("$name uses ${s.fontFamily}")
            }
        }
    }

    @Test fun pokiTypographyUsesOnlyTheBundledFonts() = check(pokiStyles)
    @Test fun m3TypographyUsesOnlyTheBundledFonts() = check(m3)

    /** UI audit A2: control labels (tabs, segments, chips) are the body face 600 with tabular figures, at the tag size. */
    @Test fun tagIsTheBodyFace600WithTabularFigures() {
        val s = poki.tag
        assertEquals(AppFont.Body, s.fontFamily)
        assertEquals(FontWeight.SemiBold, s.fontWeight)
        assertEquals(LabelSp, s.fontSize.value); assertEquals(15f, s.lineHeight.value)
        assertTrue(s.fontFeatureSettings.orEmpty().contains("tnum"))
    }

    /** The pixel face stays only for the bottom-nav labels and type chips: [PokiTypography.pixelTag]. */
    @Test fun pixelTagIsDepartureMono13WithSlightTracking() {
        val s = poki.pixelTag
        assertEquals(AppFont.Pixel, s.fontFamily)
        assertEquals(LabelSp, s.fontSize.value)
        assertEquals(13f, s.fontSize.value); assertEquals(15f, s.lineHeight.value)
        assertTrue(s.letterSpacing.isEm); assertEquals(0.01f, s.letterSpacing.value, 1e-6f)
    }

    /** Owner 2026-12-22: buttons and badges (label) are the body face 600 unless [PixelChrome] keeps them pixel. */
    @Test fun labelIs13AndItsFaceFollowsPixelChrome() {
        val s = poki.label
        assertEquals(LabelSp, s.fontSize.value)
        assertEquals(13f, s.fontSize.value); assertEquals(15f, s.lineHeight.value)
        if (PixelChrome) assertEquals(poki.pixelTag, s)
        else {
            assertEquals(AppFont.Body, s.fontFamily); assertEquals(FontWeight.SemiBold, s.fontWeight)
        }
    }

    /** Section headers: the body face 600 with modest tracking, or (with [PixelChrome]) Departure Mono with wide tracking. */
    @Test fun eyebrowIs11AndItsFaceFollowsPixelChrome() {
        val s = poki.eyebrow
        assertEquals(11f, s.fontSize.value); assertEquals(14f, s.lineHeight.value)
        assertTrue(s.letterSpacing.isEm)
        if (PixelChrome) {
            assertEquals(AppFont.Pixel, s.fontFamily); assertEquals(0.06f, s.letterSpacing.value, 1e-6f)
        } else {
            assertEquals(AppFont.Body, s.fontFamily); assertEquals(FontWeight.SemiBold, s.fontWeight)
            assertEquals(0.04f, s.letterSpacing.value, 1e-6f)
        }
    }

    /** Density pass: headings are semibold, never 700, so the app reads light. */
    @Test fun titleHeadlineAndDisplayAreInterSemiBold() {
        for ((s, size, lh) in listOf(Triple(poki.title, 18f, 22f), Triple(poki.headline, 20f, 24f), Triple(poki.display, 26f, 32f))) {
            assertEquals(AppFont.Body, s.fontFamily)
            assertEquals(FontWeight.SemiBold, s.fontWeight)
            assertEquals(size, s.fontSize.value); assertEquals(lh, s.lineHeight.value)
        }
        assertEquals(TitleSp, poki.title.fontSize.value)
    }

    @Test fun noRoleIsHeavierThanSemiBold() {
        for ((name, s) in pokiStyles) assertTrue(name, (s.fontWeight ?: FontWeight.Normal) <= FontWeight.SemiBold)
    }

    @Test fun topBarTitleStepsAre17Then15() {
        val (big, small) = poki.titleSteps
        assertEquals(poki.title, big)
        assertEquals(AppFont.Body, small.fontFamily); assertEquals(FontWeight.SemiBold, small.fontWeight)
        assertEquals(15f, small.fontSize.value, 1e-4f)
    }

    /** UI audit A2: numbers are the body face with tabular figures, so "+0.8" has a narrow point (no monospace). */
    @Test fun numbersAreTheBodyFaceWithTabularFigures() {
        assertEquals(AppFont.Body, AppFont.Numbers)
        assertEquals(AppFont.Body, NumberStyle.fontFamily)
        assertEquals("tnum", NumberStyle.fontFeatureSettings)
    }

    @Test fun numbersUseOneFace() {
        for (s in listOf(poki.numberDense, poki.numberHero, poki.numberMid)) {
            assertEquals(AppFont.Numbers, s.fontFamily)
            assertEquals("tnum", s.fontFeatureSettings)
        }
        assertEquals(FontWeight.Medium, poki.numberDense.fontWeight); assertEquals(FontWeight.SemiBold, poki.numberHero.fontWeight)
        assertEquals(13f, poki.numberDense.fontSize.value); assertEquals(18f, poki.numberDense.lineHeight.value)
        assertEquals(24f, poki.numberHero.fontSize.value); assertEquals(28f, poki.numberHero.lineHeight.value); assertEquals(TextUnit.Unspecified, poki.numberHero.letterSpacing) // the design tracks only section labels
        assertEquals(18f, poki.numberMid.fontSize.value); assertEquals(22f, poki.numberMid.lineHeight.value); assertEquals(FontWeight.SemiBold, poki.numberMid.fontWeight)
        assertEquals(TextUnit.Unspecified, poki.numberMid.letterSpacing)
    }

    @Test fun textPageStyles() {
        assertEquals(16f, poki.textBody.fontSize.value); assertEquals(24f, poki.textBody.lineHeight.value); assertEquals(FontWeight(400), poki.textBody.fontWeight)
        assertEquals(18f, poki.textHeading.fontSize.value); assertEquals(24f, poki.textHeading.lineHeight.value); assertEquals(FontWeight(600), poki.textHeading.fontWeight)
        for (s in listOf(poki.textBody, poki.textHeading)) assertEquals(AppFont.Body, s.fontFamily)
    }

    @Test fun pixelLabelsAreAtLeast13() {
        assertEquals(13.sp, poki.tag.fontSize)
        assertEquals(13.sp, poki.pixelTag.fontSize)
        assertEquals(13.sp, poki.label.fontSize)
        assertEquals(13f, LabelSp)
    }

    @Test fun longLabelsUseInter() {
        assertTrue(fitsPixelLabel("Best 6"))
        assertTrue(fitsPixelLabel("Check data"))
        assertFalse(fitsPixelLabel("Check for data update"))
        assertFalse(fitsPixelLabel("Charizard-Mega-Y")) // 16 characters
        assertFalse(fitsPixelLabel("Sitrus Berry 61%"))
        assertTrue(fitsPixelLabel("  Mega Z  ")) // trimmed
    }

    @Test fun separatorsAndNumbersAreNotWords() {
        assertTrue(fitsPixelLabel("Holders · 12"))
        assertTrue(fitsPixelLabel("Moves · 4"))
        assertFalse(fitsPixelLabel("Three plain words"))
    }

    @Test fun interFallbackDropsPixelTracking() {
        val s = poki.pixelTag.forLabel("A FOLDER NAME THAT IS LONG")
        assertEquals(AppFont.Body, s.fontFamily)
        assertNotEquals(poki.pixelTag.letterSpacing, s.letterSpacing)
        assertEquals(poki.pixelTag.letterSpacing, poki.pixelTag.forLabel("Short").letterSpacing) // pixel labels keep theirs
    }

    /** A style that is already the body face (e.g. the eyebrow's caps tracking) keeps its own spacing on long text. */
    @Test fun forLabelLeavesTheBodyFaceAlone() {
        val body = poki.body.copy(fontWeight = FontWeight.SemiBold)
        assertEquals(body, body.forLabel("A FOLDER NAME THAT IS LONG"))
    }

    @Test fun handoffTextSizes() {
        assertEquals(14f, poki.cardTitle.fontSize.value); assertEquals(18f, poki.cardTitle.lineHeight.value)
        assertEquals(14f, poki.bodyLarge.fontSize.value); assertEquals(20f, poki.bodyLarge.lineHeight.value)
        assertEquals(13f, poki.body.fontSize.value); assertEquals(18f, poki.body.lineHeight.value)
        assertEquals(11f, poki.caption.fontSize.value); assertEquals(14f, poki.caption.lineHeight.value)
    }

    @Test fun m3RolesMapToTheHdRoles() {
        with(PokiM3Typography) {
            assertEquals(poki.display, displayLarge)
            assertEquals(poki.headline, displayMedium); assertEquals(poki.headline, displaySmall); assertEquals(poki.headline, headlineLarge)
            assertEquals(poki.title, headlineMedium); assertEquals(poki.title, headlineSmall); assertEquals(poki.title, titleLarge)
            assertEquals(poki.cardTitle, titleMedium)
            assertEquals(poki.label, titleSmall)
            assertEquals(poki.label, labelLarge); assertEquals(poki.label, labelMedium); assertEquals(poki.label, labelSmall)
        }
    }

    /** Spec: Silkscreen stays bundled only if something still uses it; after the migration nothing does. */
    @Test fun silkscreenIsNoLongerBundled() {
        val fonts = File("src/main/res/font")
        assertTrue("wrong working directory", fonts.isDirectory)
        assertTrue(fonts.list()!!.none { "silkscreen" in it })
        assertFalse(File("../licenses/OFL-Silkscreen.txt").exists())
    }
}
