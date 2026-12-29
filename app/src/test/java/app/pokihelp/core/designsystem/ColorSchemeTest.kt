package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorSchemeTest {
    @Test fun lightSchemeMatchesHandoff() {
        assertEquals(Color(0xFFFFC83D), PokiLightColors.primaryContainer)
        assertEquals(Color(0xFFFBF6EA), PokiLightColors.surface)
        assertEquals(Color(0xFF8F4400), PokiLightColors.primary)
        assertEquals(Color(0xFF2A1F35), PokiLightColors.outline)
    }

    @Test fun darkSchemeMatchesHandoff() {
        assertEquals(Color(0xFF0C0D26), PokiDarkColors.surface)
        assertEquals(Color(0xFFFFC83D), PokiDarkColors.primary)
        assertEquals(Color(0xFF7479AE), PokiDarkColors.outline)
    }

    @Test fun unnamedRolesFollowHandoffSurfaces() {
        for (c in listOf(PokiLightColors, PokiDarkColors)) {
            assertEquals(c.surfaceContainerHighest, c.surfaceVariant)
            assertEquals(c.onSurface, c.onBackground)
            assertEquals(c.surface, c.surfaceTint)
        }
    }

    @Test fun alphaColorsAreConvertedFromRrggbbaa() {
        assertEquals(Color(0x8C2A1F35), PokiLightExtended.scrim)
        assertEquals(Color(0x99000000), PokiDarkExtended.scrim)
        assertEquals(Color(0xFF1C6E31), PokiLightExtended.success)
        assertEquals(Color(0xFFFFB870), PokiDarkExtended.warning)
    }

    @Test fun valueAndTrackMatchTheDesign() {
        assertEquals(Color(0xFF00617F), PokiLightExtended.value); assertEquals(Color(0xFFD8CAA9), PokiLightExtended.track)
        assertEquals(Color(0xFF6EDAFF), PokiDarkExtended.value); assertEquals(Color(0xFF3B4178), PokiDarkExtended.track)
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) {
            assertTrue(contrast(e.value, e.track) >= 3.0)
            assertTrue(contrast(e.value, e.cardFill) >= 3.0)
        }
        assertEquals(Color(0xFF6EDAFF), PokiLightExtended.selectedValue); assertEquals(Color(0xFF00617F), PokiDarkExtended.selectedValue)
        assertEquals(Color(0xFF341500), PokiLightExtended.onWarningContainer)
        assertEquals(Color(0xFF4A5190), PokiDarkColors.outlineVariant)
        assertEquals(Color(0xFFFFD2A1), PokiLightExtended.warningContainer); assertEquals(Color(0xFF5E3810), PokiDarkExtended.warningContainer)
    }

    @Test fun everyTypeHasARim() {
        for (dark in listOf(false, true)) {
            val c = pokiTypeColors(dark)
            for (t in ALL_TYPES) assertEquals("$t alpha", 1f, c[t].rim.alpha, 0f)
            assertEquals(Color(0xFF931819), c["fire"].rim)
            assertEquals(Color(0xFF343E92), c["dragon"].rim)
        }
        assertEquals(Color(0xFFF9CFC5), pokiTypeColors(false)["fire"].tint)
        assertEquals(Color(0xFF591A2D), pokiTypeColors(true)["fire"].tint)
    }

    @Test fun moveCategoryColors() {
        assertEquals(Color(0xFFFF6A3D), MoveCategoryColors.Physical)
        assertEquals(Color(0xFF4C8DFF), MoveCategoryColors.Special)
        assertEquals(Color(0xFFB0ABC2), MoveCategoryColors.Status)
        assertEquals(Color(0xFF1C1428), MoveCategoryColors.OnTile)
        assertEquals(Color(0xFF4CC764), HpBarColors.HpLeft)
    }

    @Test fun preferencesHasNoDynamicColor() {
        val names = Preferences::class.java.declaredMethods.map { it.name.lowercase() } +
            Preferences::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue(names.none { "dynamic" in it })
    }

    /** HD spec §2: hard shadows soften to the ink at 22% in light and black at 45% in dark. */
    @Test fun hdShadowsAreTranslucent() {
        for (e in listOf(PokiLightExtended.shadow, PokiLightExtended.cardShadow)) assertEquals(Color(0x382A1F35), e)
        for (e in listOf(PokiDarkExtended.shadow, PokiDarkExtended.cardShadow)) assertEquals(Color(0x73000000), e)
    }

    /** HD spec §4: cleaner bright cream, light theme only. */
    @Test fun lightThemeIsTheCleanerBrightCream() {
        with(PokiLightColors) {
            for (c in listOf(background, surface, surfaceTint, inverseOnSurface)) assertEquals(Color(0xFFFBF6EA), c)
            assertEquals(Color(0xFFFFFDF7), surfaceContainerLowest)
            assertEquals(Color(0xFFF5EEDD), surfaceContainerLow)
            assertEquals(Color(0xFFEFE6D0), surfaceContainer)
            assertEquals(Color(0xFFE8DCC2), surfaceContainerHigh)
            assertEquals(Color(0xFFE0D2B4), surfaceContainerHighest); assertEquals(Color(0xFFE0D2B4), surfaceVariant)
            assertEquals(Color(0xFFC4B48E), outlineVariant)
        }
        assertEquals(Color(0xFF0C0D26), PokiDarkColors.background) // dark unchanged
    }

    /** Every text role keeps AA on every light surface. */
    @Test fun lightTextKeepsAaOnEveryCreamSurface() {
        with(PokiLightColors) {
            for (bg in listOf(background, surfaceContainerLowest, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest)) {
                for (fg in listOf(onSurface, onSurfaceVariant, primary)) {
                    val r = contrastRatio(fg, bg)
                    assertTrue("$fg on $bg is $r", r >= AA_CONTRAST)
                }
            }
        }
    }
}
