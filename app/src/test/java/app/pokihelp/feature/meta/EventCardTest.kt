package app.pokihelp.feature.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Q98: a library row's six sprites shrink, then wrap, before they overflow; the text sits above them, so font size never squeezes them. */
class EventCardTest {
    @Test fun librarySpritesFitAPhoneAtFullSize() {
        assertEquals(TourSprites(34, 5, false), tourSprites(tourSpriteRoom(379f))) // 411dp: content 379
        assertEquals(TourSprites(34, 5, false), tourSprites(tourSpriteRoom(328f))) // 360dp: content 328
        assertEquals(TourSprites(34, 5, false), tourSprites(tourSpriteRoom(288f))) // 320dp: content 288
        assertEquals(TourSprites(28, 3, false), tourSprites(tourSpriteRoom(230f)))
        assertEquals(TourSprites(28, 3, true), tourSprites(tourSpriteRoom(200f)))
    }

    @Test fun sixSpritesFillTheirRoomExactly() {
        assertEquals(229f, 6 * 34f + 5 * 5f, 0f); assertTrue(tourSprites(228f).size == 28)
        assertEquals(183f, 6 * 28f + 5 * 3f, 0f); assertTrue(tourSprites(182f).wrap)
    }
}
