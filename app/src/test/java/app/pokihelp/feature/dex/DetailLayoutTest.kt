package app.pokihelp.feature.dex

import org.junit.Assert.assertEquals
import org.junit.Test

class DetailLayoutTest {
    @Test fun liveNotesReadAsDecided() {
        assertEquals("The live ladder gives ranks only. The lists below are in order, most used first.", LIVE_SHARES_NOTE)
    }
}
