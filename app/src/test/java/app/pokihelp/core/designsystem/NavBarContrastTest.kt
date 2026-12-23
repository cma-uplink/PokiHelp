package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import app.pokihelp.core.designsystem.art.WardekoIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bottom bar's contrast floors (WCAG relative luminance) in light and dark, against both halves of the bar's gradient. */
class NavBarContrastTest {
    private fun lin(c: Float) = if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    private fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    private fun contrast(a: Color, b: Color): Float { val (hi, lo) = listOf(lum(a), lum(b)).sortedDescending(); return (hi + 0.05f) / (lo + 0.05f) }

    private val modes = listOf("light" to PokiLightExtended, "dark" to PokiDarkExtended)

    private fun floor(what: String, fg: Color, e: PokiExtendedColors, min: Float, mode: String) {
        for (bg in listOf(e.navTop, e.navBottom)) assertTrue("$mode $what ${contrast(fg, bg)} < $min", contrast(fg, bg) >= min)
    }

    @Test fun iconOutlinesHoldThreeToOneLitAndUnlit() {
        for ((mode, e) in modes) for (lit in listOf(true, false)) {
            val outline = WardekoIcons.palette(WardekoIcons.navColouring(lit, e.navBarIsLight)).getValue('o')
            floor(if (lit) "lit outline" else "unlit outline", outline, e, 3f, mode)
        }
    }

    @Test fun labelsHoldAa() {
        for ((mode, e) in modes) { floor("label", e.navLabel, e, 4.5f, mode); floor("active label", e.navLabelActive, e, 4.5f, mode) }
    }

    @Test fun activeIndicatorHoldsThreeToOne() {
        for ((mode, e) in modes) floor("indicator", e.navIndicator, e, 3f, mode)
    }

    @Test fun activeLabelIsStrongerThanInactive() {
        for ((mode, e) in modes) assertTrue(mode, contrast(e.navLabelActive, e.navBottom) > contrast(e.navLabel, e.navBottom))
    }

    /** "Lantern off": the unlit colouring keeps the lit one's outline and navy pixels and changes only the gold keys. */
    @Test fun unlitChangesOnlyTheGold() {
        for ((mode, e) in modes) {
            val lit = WardekoIcons.palette(WardekoIcons.navColouring(true, e.navBarIsLight))
            val unlit = WardekoIcons.palette(WardekoIcons.navColouring(false, e.navBarIsLight))
            assertEquals(mode, setOf('g', 'y'), lit.keys.filter { lit[it] != unlit[it] }.toSet())
        }
    }

    @Test fun barKeepsItsTwoToneGradientAndTheLightBarIsParchment() {
        for ((mode, e) in modes) assertTrue(mode, e.navTop != e.navBottom)
        assertTrue(PokiLightExtended.navBarIsLight); assertTrue(!PokiDarkExtended.navBarIsLight)
    }
}
