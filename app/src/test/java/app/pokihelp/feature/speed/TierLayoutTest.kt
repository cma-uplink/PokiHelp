package app.pokihelp.feature.speed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** tierNumbersBeside(row width, number columns, You column width, widest name word), all in dp. */
class TierLayoutTest {
    @Test fun wideOneColumnBeside() = assertTrue(tierNumbersBeside(328f, 1, 52f, 100f))
    @Test fun threeColumnsAt320Stack() = assertFalse(tierNumbersBeside(288f, 3, 52f, 90f))
    @Test fun largeFontStacksSooner() = assertFalse(tierNumbersBeside(300f, 2, 68f, 130f))
    @Test fun tabletBeside() = assertTrue(tierNumbersBeside(800f, 3, 68f, 130f))

    // 411dp phone at font 1.0: a 379dp row keeps 103dp for the name with the You column reserved.
    @Test fun phone411KeepsNumbersBesideWithTheYouColumn() = assertTrue(tierNumbersBeside(379f, 3, 52f, 100f))
    @Test fun aLongWordThatWouldBreakStacks() = assertFalse(tierNumbersBeside(379f, 3, 52f, 110f))
}
