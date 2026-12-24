package app.pokihelp.feature.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Q98: the event card's six sprites shrink, then wrap, before they overflow a 360dp phone. */
class EventCardTest {
    @Test fun eventSpritesShrinkThenWrap() {
        assertEquals(TourSprites(34, 5, false), tourSprites(tourSpriteRoom(355f, 1f)))  // 411dp: card inner 355
        assertEquals(TourSprites(28, 3, false), tourSprites(tourSpriteRoom(304f, 1f)))  // 360dp: inner 304
        assertEquals(TourSprites(28, 3, true), tourSprites(tourSpriteRoom(304f, 1.3f)))
    }

    @Test fun sixSpritesFillTheirRoomExactly() {
        assertEquals(229f, 6 * 34f + 5 * 5f, 0f); assertTrue(tourSprites(228f).size == 28)
        assertEquals(183f, 6 * 28f + 5 * 3f, 0f); assertTrue(tourSprites(182f).wrap)
    }

    @Test fun arrowRowSaysHowManyMoreAndSpeaksIt() {
        assertEquals("+4", moreTeamsLabel(4))
        assertEquals("Show 4 more teams", moreTeamsSpoken(4, expanded = false))
        assertEquals("Show fewer teams", moreTeamsSpoken(4, expanded = true))
    }
}
