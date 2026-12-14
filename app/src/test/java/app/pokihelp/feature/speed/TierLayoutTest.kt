package app.pokihelp.feature.speed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TierLayoutTest {
    @Test fun wideOneColumnBeside() = assertTrue(tierNumbersBeside(328f, 1, 1f))
    @Test fun threeColumnsAt320Stack() = assertFalse(tierNumbersBeside(288f, 3, 1f))
    @Test fun largeFontStacksSooner() = assertFalse(tierNumbersBeside(300f, 2, 1.3f))
    @Test fun tabletBeside() = assertTrue(tierNumbersBeside(800f, 3, 1.3f))
}
