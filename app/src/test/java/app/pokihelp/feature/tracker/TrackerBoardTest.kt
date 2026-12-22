package app.pokihelp.feature.tracker

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerBoardTest {
    @Test fun sidesSitBesideEachOtherOnlyWhenTheyFit() {
        assertFalse(sidesBesideEachOther(columns = 2, perSide = 2)) // phone, Doubles: Theirs above Yours
        assertTrue(sidesBesideEachOther(columns = 4, perSide = 2))  // tablet
        assertTrue(sidesBesideEachOther(columns = 2, perSide = 1))  // Singles
    }
}
