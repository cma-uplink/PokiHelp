package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One-line calc fields and side tiles (gate smoke fix): widths a field needs, when two share a row, how the nature fits. */
class CalcFieldsTest {
    @Test fun aFieldNeedsItsFixedPartsPlusTheValue() {
        // padding 10 + label (min 52) + 8 + icon 28 + 8 + value + 8 + chevron 16 + padding 10
        assertEquals(190f, fieldNeedDp(30f, 50f, ITEM_ICON), 0.01f)
        assertEquals(162f, fieldNeedDp(60f, 50f), 0.01f)
        assertEquals(100f, fieldValueRoomDp(212f, 60f), 0.01f)
    }

    // Panel widths (on the page, no card): 411 dp → 379, 360 dp → 328; at 1.3x text "Life Orb" at the floor needs about 200 dp.
    @Test fun itemAndAbilityStackWhenEitherCannotKeepOneLine() {
        assertFalse(fieldsPairFit(328f, 200f, 150f))
        assertFalse(fieldsPairFit(379f, 188f, 150f))
        assertTrue(fieldsPairFit(700f, 200f, 150f))
        assertTrue(fieldsPairFit(379f, 185f, 185f))
        assertFalse(fieldsPairFit(379f, 186f, 100f))
    }

    @Test fun natureShrinksBeforeItsStatChangeMovesDown() {
        assertEquals(NatureFit.ONE_LINE, natureFit(130f, 120f, 100f))
        assertEquals(NatureFit.ONE_LINE_SMALL, natureFit(110f, 120f, 100f))
        assertEquals(NatureFit.TWO_LINES, natureFit(90f, 120f, 100f))
    }

    @Test fun sideTilesPutTheEyebrowOnTopWhenItWouldClip() {
        // 411 dp: 163 dp tiles leave 77 dp beside a 40 dp sprite; 360 dp: 138 dp tiles leave 60 dp beside a 32 dp sprite.
        assertFalse(sideTileStacked(163f, 40f, 69f, 75f))
        assertTrue(sideTileStacked(163f, 40f, 69f, 80f))
        assertTrue(sideTileStacked(138f, 32f, 69f, 55f))
    }

    // Item swap rows: 360 dp at 1.3x leaves about 272 dp; "Choice Band" ~100, a range ~110, "Guaranteed 3HKO" ~122.
    @Test fun itemSwapVerdictMovesUnderTheRangeWhenTheRowIsFull() {
        assertTrue(swapRowStacked(272f, 100f, 110f, 122f))
        assertFalse(swapRowStacked(347f, 85f, 85f, 100f))
        assertFalse(swapRowStacked(300f, 100f, 84f, 100f))
        assertTrue(swapRowStacked(300f, 100f, 85f, 100f))
    }
}
