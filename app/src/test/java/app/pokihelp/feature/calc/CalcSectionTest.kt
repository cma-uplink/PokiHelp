package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class CalcSectionTest {
    @Test fun fieldSummaryGetsWhatTheLabelLeaves() {
        // 328dp row (360dp less the page padding), "FIELD" at 40dp, an 8dp gap: the summary and chevron get the other 280dp.
        assertEquals(280f, trailingRoomDp(328f, 40f, 8f))
        // A label as wide as the row leaves nothing, never a negative width.
        assertEquals(0f, trailingRoomDp(40f, 60f, 8f))
        assertEquals(0f, trailingRoomDp(48f, 40f))
    }
}
