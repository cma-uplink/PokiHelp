package app.pokihelp.feature.pro

import app.pokihelp.core.data.meta.Mover
import org.junit.Assert.assertEquals
import org.junit.Test

/** Q91: live ladder places read as arrows; share points keep their words. */
class PlacesTrendTest {
    @Test fun livePlacesReadAsArrows() {
        assertEquals("▲ 4", trendText(Mover.RISING, 4.0, places = true))
        assertEquals("▼ 1", trendText(Mover.FALLING, -1.0, places = true))
        assertEquals("up 4 places", trendSpoken(Mover.RISING, 4.0, places = true))
        assertEquals("down 1 place", trendSpoken(Mover.FALLING, -1.0, places = true))
        assertEquals("Up 3.1", trendText(Mover.RISING, 0.031)) // share points keep their words
    }
}
