package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which chips a [CompactFilterRow] keeps on its one line ([filterRowFit]): all that fit in order, a picked one that would be hidden at the front, "+N" for the others. */
class FilterRowFitTest {
    private val five = List(5) { 100 }
    private val none = List(5) { false }

    @Test fun allFitShowsEveryChipAndNoMore() = assertEquals(listOf(0, 1, 2, 3, 4), filterRowFit(five, none, 10, 540, 60))
    @Test fun fillsInOrderWithRoomForTheMoreChip() = assertEquals(listOf(0, 1, 2), filterRowFit(five, none, 10, 3 * 110 + 60, 60))
    @Test fun theGapBeforeTheMoreChipCounts() = assertEquals(listOf(0, 1), filterRowFit(five, none, 10, 3 * 110 + 59, 60))

    @Test fun aPickedChipThatWouldBeHiddenComesFirst() {
        val picked = listOf(false, false, false, false, true)
        assertEquals(listOf(4, 0, 1), filterRowFit(five, picked, 10, 3 * 110 + 60, 60))
    }

    @Test fun severalHiddenPickedComeFirstThenTheRestInOrder() {
        val picked = listOf(false, true, false, true, true)
        assertEquals(listOf(3, 4, 1), filterRowFit(five, picked, 10, 3 * 110 + 60, 60))
    }

    @Test fun aWideOneIsSkippedSoAShorterLaterOneUsesTheRoom() {
        // 0 fits, 1 (wide) does not, 2 still does; 3 then has no room left.
        assertEquals(listOf(0, 2), filterRowFit(listOf(100, 300, 50, 100), List(4) { false }, 10, 300, 60))
    }

    @Test fun nothingFitsLeavesOnlyTheMoreChip() = assertEquals(emptyList<Int>(), filterRowFit(listOf(200, 200), listOf(false, false), 10, 150, 60))
    @Test fun emptyRowIsEmpty() = assertEquals(emptyList<Int>(), filterRowFit(emptyList(), emptyList(), 10, 300, 60))

    @Test fun theMoreChipSaysHowManyOfWhatAndThatItOpensAList() {
        assertEquals("3 more Type options, opens list", moreOptionsSpoken(3, "Type", 0))
        assertEquals("2 more Weather options, 1 selected, opens list", moreOptionsSpoken(2, "Weather", 1))
        assertEquals("4 more options, opens list", moreOptionsSpoken(4, null, 0))
    }
}
