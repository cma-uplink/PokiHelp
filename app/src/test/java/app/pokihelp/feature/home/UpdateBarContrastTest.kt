package app.pokihelp.feature.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateBarContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun updateBarFillReadsOnItsTrackInBothThemes() {
        for (c in listOf(PokiLightColors, PokiDarkColors)) {
            val r = contrast(c.onPrimaryContainer, UpdateBarTrack)
            assertTrue("fill on track is $r", r >= 3f)
        }
    }
}
