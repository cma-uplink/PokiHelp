package app.pokihelp.feature.search

import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfColumnsTest {
    @Test fun fillsTheWidthWithWholeTiles() = assertEquals(4 to 87, shelfColumns(372, 80, 8)) // 4 x 87 + 3 x 8 = 372
    @Test fun exactFit() = assertEquals(2 to 80, shelfColumns(168, 80, 8))
    @Test fun oneShortOfAnotherTile() = assertEquals(1 to 167, shelfColumns(167, 80, 8))
    @Test fun alwaysAtLeastOneTile() = assertEquals(1 to 60, shelfColumns(60, 80, 8))
}
