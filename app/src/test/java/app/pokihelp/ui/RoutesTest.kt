package app.pokihelp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutesTest {
    @Test fun countersRoute() {
        assertEquals("counters", Routes.counters())
        assertEquals("counters?threat=garchomp", Routes.counters("garchomp"))
        assertEquals("counters?threat=garchomp&team=t1", Routes.counters("garchomp", "t1"))
    }
}
