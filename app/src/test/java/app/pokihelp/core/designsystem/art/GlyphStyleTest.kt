package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlyphStyleTest {
    @Test fun boldDoublesALineAndGrowsByOne() =
        assertEquals(listOf("##.", "###", ".##"), PixelIcons.bold(listOf("#.", ".#")))

    @Test fun colouriseOutlinesTheMaskInInk() {
        val (rows, palette) = PixelIcons.colourise(listOf("##", "##"), VoxelIcons.GOLD.h, VoxelIcons.GOLD.m, VoxelIcons.GOLD.l)
        assertEquals(16, rows.size)
        // 2x2 mask centred at (7,7): light top row, dark bottom row, ink on each side.
        assertEquals("khhk", rows[7].substring(6, 10))
        assertEquals('k', rows[6][7]); assertEquals('h', rows[7][7]); assertEquals('l', rows[8][7]); assertEquals('k', rows[9][7])
        assertEquals(VoxelIcons.INK, palette['k'])
    }

    @Test fun colouredGlyphsCarryTheirOwnColours() {
        PixelIcons.coloured.forEach { v ->
            val fills = v.root.filterIsInstance<VectorPath>().map { (it.fill as SolidColor).value }.toSet()
            assertTrue("${v.name} has ink plus a fill", fills.size >= 2 && VoxelIcons.INK in fills)
            assertTrue(v.name, PixelIcons.isColoured(v))
        }
    }

    @Test fun utilityGlyphsStaySingleColour() {
        listOf(PixelIcons.back, PixelIcons.chevronDown, PixelIcons.search, PixelIcons.check, PixelIcons.star).forEach { v ->
            assertEquals(v.name, 1, v.root.filterIsInstance<VectorPath>().size)
            assertFalse(v.name, PixelIcons.isColoured(v))
        }
    }
}
