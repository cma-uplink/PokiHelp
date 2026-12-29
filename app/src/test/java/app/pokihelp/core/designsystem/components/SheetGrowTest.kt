package app.pokihelp.core.designsystem.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The half sheet grows with a drag up before its list scrolls, and never past its own content. */
class SheetGrowTest {
    private fun SheetGrow.up(px: Float) = 0f - onPreScroll(Offset(0f, -px), NestedScrollSource.UserInput).y

    @Test fun growsToTheMostThenTheListScrolls() {
        val g = SheetGrow(400f, 700f); g.laidOut(400)
        assertEquals(200f, g.up(200f)); g.laidOut(600)
        assertEquals(100f, g.up(200f)); g.laidOut(700)
        assertTrue(g.full); assertEquals(0f, g.up(50f))
        assertEquals(Offset.Zero, g.onPreScroll(Offset(0f, 50f), NestedScrollSource.UserInput)) // down is the list's
    }

    @Test fun aShortSheetTakesNoDrag() {
        val g = SheetGrow(400f, 700f); g.laidOut(250)
        assertTrue(g.full); assertEquals(0f, g.up(80f))
        g.laidOut(400) // more was read and it fills the half
        assertFalse(g.full); assertEquals(80f, g.up(80f))
    }

    @Test fun stopsWhereTheContentEnds() {
        val g = SheetGrow(400f, 700f); g.laidOut(400)
        g.up(100f); g.laidOut(460) // all of it shows
        assertTrue(g.full); assertEquals(0f, g.up(80f))
        g.drag(30f); assertEquals(430f, g.height); assertFalse(g.dropped())
        g.drag(200f); assertTrue(g.dropped())
    }
}
