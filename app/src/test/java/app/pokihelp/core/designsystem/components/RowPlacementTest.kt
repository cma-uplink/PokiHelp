package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.Density
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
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

    @Test fun theLabelGoesUnderTheValueOnlyWhenTheRowIsNarrowForItsText() {
        assertTrue(valueStacks(300f, 1.3f)) // 320dp phone, large text
        assertTrue(valueStacks(328f, 1.3f))
        assertFalse(valueStacks(300f, 1f))
        assertFalse(valueStacks(328f, 1f)) // 360dp
        assertFalse(valueStacks(379f, 1.3f)) // 411dp
    }

    /** Every Dex row at 320dp/1.3: the type chips stay on one line and no word of a name breaks, beside the value column. */
    @Test fun dexRowsKeepTheirColumnsAtTheSmallestSize() {
        val s = 1.3f; val chrome = ChromeMaxFontScale
        val value = maxOf(AppFonts.jetBrains("888", 14f, s), AppFonts.departure("BST", 13f, chrome))
        val room = 300 - 40 - 10 - 10 - value
        for (p in RealData.data.species.filter { it.status == "legal" }) {
            val chips = p.types.sumOf { AppFonts.departure(it.uppercase(), 11f, chrome) + 8.0 + 18 } + 6 * (p.types.size - 1) // 18: the type glyph
            assertTrue("${p.name} chips $chips of $room", chips <= room)
            val nameRoom = room - AppFonts.jetBrains("${p.num}", 14f, s) - 8
            for (w in nameWords(p.name)) assertTrue("${p.name}: $w", AppFonts.inter(w, 14f, s) <= nameRoom)
        }
    }
}
