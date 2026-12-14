package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelArt
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavIconScaleTest {
    private val densities = listOf(1.5f, 2.0f, 2.625f, 3.0f, 3.5f)
    private val fontScales = listOf(1.0f, 1.3f)

    @Test fun everyKeyFitsTheBarContentAtWholeScales() {
        for (d in densities) for (fs in fontScales) for (gap in 0..3) {
            val pk = PixelArt.integerScale(PedestalSize.Medium.width, PedestalSize.Medium.width.toFloat(), d)
            val target = PixelArt.integerScale(24, 32f, d)
            val avail = (56 * d).roundToInt() // 64dp minus trim and bottom edge
            val hop = (4 * d).roundToInt()
            val label = ceil(16 * fs * d).toInt()
            val s = navIconScale(target, avail, hop, label, gap, pk)
            val tag = "d=$d fs=$fs gap=$gap s=$s"
            assertTrue(tag, s in 1..target)
            // The key NavKey actually lays out (navKeyHeightPx), plus the label, fits the bar.
            assertTrue(tag, navKeyHeightPx(s, gap, pk, hop) + label <= avail)
        }
    }

    // Pins the layout: icon above its empty rows, pedestal 8 rows, feet sunk 2 rows (24px art).
    @Test fun keyHeightMatchesTheArt() {
        assertEquals(30, navKeyHeightPx(scale = 1, gap = 0, pk = 1, hop = 0))
        assertEquals(60, navKeyHeightPx(scale = 2, gap = 3, pk = 2, hop = 6))
    }

    @Test fun overflowingKeyFloorsAtOne() = assertTrue(navIconScale(4, 10, 6, 30, 0, 1) == 1)
}
