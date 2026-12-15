package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.Density
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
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
     * Every Dex row at 320dp/1.3 through the row's own geometry: the style it picks keeps every name word whole, and the type
     * chips fit the text column on one line. Widths come from the app's fonts (px = dp at density 1).
     */
    @Test fun dexRowsKeepTheirColumnsAtTheSmallestSize() {
        val scale = 1.3f; val chrome = minOf(scale, ChromeMaxFontScale); val row = 300 // 320dp less 10dp a side
        val stacked = valueStacks(row.toFloat(), scale)
        fun px(w: Float) = ceil(w).toInt()
        for (p in RealData.data.species.filter { it.status == "legal" }) {
            val tr = trailingPx(0, px(AppFonts.jetBrains("${p.baseStats.total}", 14f, scale)), px(AppFonts.departure("BST", 13f, chrome)), stacked, 4)
            val sizes = listOf(15f, 14f) // rowStyles: the card title, then 14sp SemiBold
            val m = RowMeasure(
                full = sizes.map { px(AppFonts.inter(p.name, it, scale)) },
                widest = sizes.map { sp -> nameWords(p.name).maxOf { px(AppFonts.inter(it, sp, scale)) } },
                numberPx = px(AppFonts.jetBrains("${p.num}", 14f, scale)), trailingPx = tr,
            )
            val style = rowStyleIndex(m, row, d)
            assertTrue("${p.name}: a word breaks", m.widest[style] <= rowNamePx(row, m, d))
            // Chip: the label, 4dp padding a side (narrow), a 1dp border, and room for a type glyph: an upper bound.
            val chips = p.types.sumOf { px(AppFonts.departure(it.uppercase(), 11f, chrome)) + 10 + 18 } + 6 * (p.types.size - 1)
            assertTrue("${p.name} chips $chips", chips <= rowTextPx(row, tr, d))
        }
    }

    @Test fun symbolsShowOnlyWhenTheWidestPairFitsBesideTheWidestValue() {
        // 300 less 50 for the sprite, 26 for the value and a 10 gap leaves 214.
        assertTrue(rowShowsSymbols(300, valuePx = 26, widestPairPx = 214, d))
        assertFalse(rowShowsSymbols(300, valuePx = 26, widestPairPx = 215, d))
    }

    /** Two of the longest type names with symbols at [scale] (px = dp); [symbol] is the art and its gap. */
    private fun pair(scale: Float, pad: Int, symbol: Int) = pairPx(11f * minOf(scale, ChromeMaxFontScale) * LABEL_LETTER_EM, pad, symbol, 6)

    /** The room kept for a list's value is never less than any value the app shows there, in either arrangement. */
    @Test fun valueRoomCoversEveryValue() {
        for (scale in listOf(1f, 1.15f, 1.3f, 2f)) for (stacked in listOf(true, false)) {
            val chrome = minOf(scale, ChromeMaxFontScale)
            fun w(value: String, label: String?, icon: Int = 0) = trailingPx(
                icon, ceil(AppFonts.jetBrains(value, 14f, scale)).toInt(), label?.let { ceil(AppFonts.departure(it, 13f, chrome)).toInt() }, stacked, 4,
            )
            for ((v, l) in listOf("780" to "BST", "200" to "SPE")) assertTrue("$v $l at $scale", w(v, l) <= valueRoom(true, stacked, scale).value + 1)
            for ((v, l) in listOf("12.3%" to "SETS", "No build" to null, "12" to "builds")) {
                assertTrue("$v $l at $scale", w(v, l) <= valueRoom(false, stacked, scale).value + 1)
            }
            assertTrue("Hidden at $scale", w("Hidden", null, icon = 16) <= valueRoom(false, stacked, scale).value + 1)
        }
    }

    /** What the Dex shows at the sizes we design for: symbols everywhere, because the value column leaves room for them. */
    @Test fun theDexShowsSymbolsAtEveryDesignSize() {
        // Row width, font scale, chip padding: 320dp, 360dp and 411dp phones. 19dp is the widest art plus its gap.
        for ((row, scale, pad) in listOf(Triple(300, 1.3f, 4), Triple(300, 1f, 4), Triple(328, 1f, 6), Triple(328, 1.3f, 6), Triple(379, 1f, 6), Triple(379, 1.3f, 6))) {
            val room = ceil(valueRoom(true, valueStacks(row.toFloat(), scale), scale).value).toInt()
            assertTrue("$row at $scale", rowShowsSymbols(row, room, pair(scale, pad, 19), d))
        }
        // A list of words ("No build", "Hidden") at 320dp with large text has no room: the symbols go, the layout stays.
        assertFalse(rowShowsSymbols(300, ceil(valueRoom(false, true, 1.3f).value).toInt(), pair(1.3f, 4, 15), d))
    }
}
