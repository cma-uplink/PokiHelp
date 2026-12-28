package app.pokihelp.core.domain.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

class SwitchCacheTest {
    @Test fun theCacheNeverGrowsPastItsCap() {
        val map = ConcurrentHashMap<Int, Int>()
        for (i in 0 until 1_000) { assertEquals(i * 2, map.keep(i, 100) { i * 2 }); assertTrue("${map.size}", map.size <= 100) }
    }

    @Test fun aKeptValueIsNotWorkedOutAgain() {
        val map = ConcurrentHashMap<String, Int>()
        var made = 0
        repeat(3) { assertEquals(7, map.keep("a", 10) { made++; 7 }) }
        assertEquals(1, made)
    }
}
