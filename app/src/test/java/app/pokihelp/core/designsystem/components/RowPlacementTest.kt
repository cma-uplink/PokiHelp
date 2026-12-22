package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.Density
import app.pokihelp.RealData
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import app.pokihelp.core.designsystem.Sprites
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RowPlacementTest {
    private val d = Density(1f)
    private fun m(trailing: Int = 40) = RowMeasure(full = listOf(160, 140), widest = listOf(80, 60), numberPx = 20, trailingPx = trailing)

    // 40 sprite + 10 gap + 8 + number 20 = 78, and 50 more for the value and its gap.
    @Test fun biggestStyleWhenTheNameFitsOnOneLine() = assertEquals(0, rowStyleIndex(m(), 288, d))
    @Test fun stepsDownToKeepOneLine() = assertEquals(1, rowStyleIndex(m(), 287, d))
    @Test fun twoLinesInTheBiggestStyleWhenNoStyleFits() = assertEquals(0, rowStyleIndex(m(), 267, d))
    @Test fun smallestStyleWhenAWordIsTight() = assertEquals(1, rowStyleIndex(m(), 200, d))
    @Test fun noValueLeavesItsRoomToTheName() = assertEquals(0, rowStyleIndex(m(trailing = 0), 238, d))

    @Test fun symbolRoomCountsTheGapBeforeThemAndOnlyTheGapsBetween() {
        assertEquals(0, symbolsRoomPx(0, 18, 4, 8))
        assertEquals(8 + 18, symbolsRoomPx(1, 18, 4, 8))
        assertEquals(8 + 2 * 18 + 4, symbolsRoomPx(2, 18, 4, 8))
    }

    @Test fun valueColumnWidths() {
        assertEquals(0, trailingPx(16, null, 20, stacked = true, gapPx = 4))
        assertEquals(30 + 4 + 20, trailingPx(0, 30, 20, stacked = false, gapPx = 4))
        assertEquals(30, trailingPx(0, 30, 20, stacked = true, gapPx = 4))
        // Stacked, the glyph stays beside the value (one line), so the row is no taller than its neighbours.
        assertEquals(16 + 4 + 30, trailingPx(16, 30, null, stacked = true, gapPx = 4))
        assertEquals(16 + 4 + 30 + 4 + 20, trailingPx(16, 30, 20, stacked = false, gapPx = 4))
    }

    @Test fun theLabelGoesUnderTheValueOnlyWhenTheRowIsNarrowForItsText() {
        assertTrue(valueStacks(300f, 1.3f)) // 320dp phone, large text
        assertTrue(valueStacks(328f, 1.3f))
        assertFalse(valueStacks(300f, 1f))
        assertFalse(valueStacks(328f, 1f)) // 360dp
        assertFalse(valueStacks(379f, 1.3f)) // 411dp
    }

    /**
     * Every Dex row at 320dp/1.3 through the row's own geometry: the style it picks keeps every name word whole beside the
     * type symbols. Widths come from the app's fonts (px = dp at density 1).
     */
    @Test fun dexRowsKeepTheirColumnsAtTheSmallestSize() {
        val scale = 1.3f; val chrome = minOf(scale, ChromeMaxFontScale); val row = 300 // 320dp less 10dp a side
        val stacked = valueStacks(row.toFloat(), scale)
        fun px(w: Float) = ceil(w).toInt()
        for (p in RealData.data.species.filter { it.status == "legal" }) {
            val shown = displayName(p)
            val tr = trailingPx(0, px(AppFonts.jetBrains("${p.baseStats.total}", 14f, scale)), px(AppFonts.departure("BST", 13f, chrome)), stacked, 4)
            val sizes = listOf(15f, 14f) // rowStyles: the card title, then 14sp SemiBold
            val m = RowMeasure(
                full = sizes.map { px(AppFonts.inter(shown, it, scale)) },
                widest = sizes.map { sp -> nameWords(shown).maxOf { px(AppFonts.inter(it, sp, scale)) } },
                numberPx = px(AppFonts.jetBrains("${p.num}", 14f, scale)), trailingPx = tr,
            )
            // The type symbols sit after the name: an 18dp bound each, 4dp apart, and the 8dp gap before them.
            val symbols = symbolsRoomPx(p.types.size, 18, 4, 8)
            // Where a word would not fit beside them, the symbols go under the name and leave it the whole line.
            val beside = if (symbolsBelow(m, row, d, Sprites.inline, symbols)) 0 else symbols
            val style = rowStyleIndex(m, row, d, Sprites.inline, beside)
            assertTrue("${shown}: a word breaks", m.widest[style] <= rowNamePx(row, m, d, Sprites.inline, beside))
        }
    }
}
