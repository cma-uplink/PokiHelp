package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun navTokensMatchSpec() {
        with(PokiLightExtended) {
            assertEquals(Color(0xFF3A2414), navTop); assertEquals(Color(0xFF2A190C), navBottom)
            assertEquals(Color(0xFF7A3E00), navTrimDark); assertEquals(Color(0xFFC9A878), navLabel); assertEquals(Color(0xFF140C06), navPedestal)
        }
        with(PokiDarkExtended) {
            assertEquals(Color(0xFF2E2560), navTop); assertEquals(Color(0xFF231C4C), navBottom)
            assertEquals(Color(0xFF6B4A00), navTrimDark); assertEquals(Color(0xFFB9B0E8), navLabel); assertEquals(Color(0xFF1A1440), navPedestal)
        }
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) {
            assertEquals(Color(0xFFFFC83D), e.navTrim); assertEquals(Color(0xFFFFE38A), e.navLabelActive); assertEquals(Color(0xFF04051A), e.navBorder)
        }
    }

    @Test fun navLabelsPassAaOnBothHalvesOfTheBar() {
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) for (bg in listOf(e.navTop, e.navBottom)) {
            assertTrue(contrast(e.navLabel, bg) >= 4.5f); assertTrue(contrast(e.navLabelActive, bg) >= 4.5f)
        }
    }

    @Test fun tabAccentsMatchSpec() {
        assertEquals(Color(0xFFFF5A5F), PokiNavAccents.home); assertEquals(Color(0xFF4C8DFF), PokiNavAccents.dex)
        assertEquals(Color(0xFFFFC83D), PokiNavAccents.calc); assertEquals(Color(0xFF4CC764), PokiNavAccents.teams)
        assertEquals(Color(0xFFB07CFF), PokiNavAccents.meta)
    }
}
