package app.pokihelp.feature.teams.page

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner (2026-12-25): "Fits my team" always lists highest points first, so every finished pass takes over the order. */
class FitsOrderTakeoverTest {
    private val quick = linkedMapOf("torkoal" to PickNumber("+8.4"), "dedenne" to PickNumber("+8.2"))
    private val full = linkedMapOf("goodrahisui" to PickNumber("+8.8"), "torkoal" to PickNumber("+8.4"), "dedenne" to PickNumber("+8.2"))

    @Test fun aNewFinishedPassAlwaysTakesOverTheOrder() {
        assertTrue(takesFitsOrder(null, quick))
        assertTrue(takesFitsOrder(quick, full)) // even when the list was scrolled during the quick pass
    }

    @Test fun nothingToTakeOverWithoutANewPass() {
        assertFalse(takesFitsOrder(quick, null))
        assertFalse(takesFitsOrder(full, full))
    }
}
