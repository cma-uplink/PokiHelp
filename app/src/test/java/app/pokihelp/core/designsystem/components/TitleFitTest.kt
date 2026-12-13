package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleFitTest {
    @Test fun picksTheLargestStyleThatFits() {
        assertEquals(0, pickTitleStyleIndex(300, listOf(200, 140)))
        assertEquals(1, pickTitleStyleIndex(150, listOf(200, 140)))
    }
    @Test fun fallsBackToTheSmallestWhenNothingFits() {
        assertEquals(1, pickTitleStyleIndex(100, listOf(200, 140)))
    }
}
