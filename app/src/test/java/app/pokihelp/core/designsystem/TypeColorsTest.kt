package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypeColorsTest {
    private fun lum(c: Color): Double {
        fun ch(v: Float): Double = v.toDouble().let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = lum(a).let { x -> lum(b).let { y -> maxOf(x, y) to minOf(x, y) } }
        return (hi + 0.05) / (lo + 0.05)
    }

    private val both = listOf(false, true).map { it to pokiTypeColors(it) }

    @Test fun everyTypeHasAnEntry() {
        for ((_, colors) in both) for (t in ALL_TYPES) assertTrue("missing $t", colors.has(t))
    }

    @Test fun chipAndTintPairsMeetAA() {
        for ((dark, colors) in both) for (t in ALL_TYPES) {
            val c = colors[t]
            assertTrue("$t chip dark=$dark", contrast(c.chip, c.onChip) >= 4.5)
            assertTrue("$t tint dark=$dark", contrast(c.tint, c.onTint) >= 4.5)
        }
    }

    /** DetailScreen's segmented controls select with chip/onChip, in light and dark, for every type. */
    @Test fun detailSegmentedSelectedPairMeetsAA() {
        for ((dark, colors) in both) for (t in ALL_TYPES) {
            val r = contrast(colors[t].chip, colors[t].onChip)
            assertTrue("$t segmented dark=$dark ratio=$r", r >= 4.5)
        }
    }

    @Test fun lookupIsCaseInsensitive() {
        for ((_, colors) in both) assertEquals(colors["fire"], colors["Fire"])
    }

    @Test fun unknownFallsBackToNormal() {
        for ((_, colors) in both) assertEquals(colors["normal"], colors["nonsense"])
    }
}
