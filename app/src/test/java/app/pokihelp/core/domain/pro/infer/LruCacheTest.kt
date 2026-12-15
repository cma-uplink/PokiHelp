package app.pokihelp.core.domain.pro.infer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.concurrent.thread
import kotlin.random.Random

class LruCacheTest {
    @Test fun dropsTheLeastRecentlyUsed() {
        val c = LruCache<Int, Int>(3)
        (1..3).forEach { k -> c.getOrPut(k) { k * 10 } }
        assertEquals(10, c[1]) // 1 is now the most recent
        c.getOrPut(4) { 40 }
        assertNull(c[2])
        assertEquals(10, c[1])
        assertEquals(3, c.size)
        assertEquals(30, c.getOrPut(3) { error("cached, not recomputed") })
    }

    @Test fun staysBoundedAndConsistentUnderConcurrentUse() {
        val c = LruCache<Int, Int>(100)
        val workers = (1..8).map { t ->
            thread {
                val r = Random(t)
                repeat(20_000) { val k = r.nextInt(500); assertEquals(k * 2, c.getOrPut(k) { k * 2 }) }
            }
        }
        workers.forEach { it.join() }
        assertTrue(c.size <= 100)
    }
}
