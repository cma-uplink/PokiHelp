package app.pokihelp.core.designsystem

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.20 item 5 and the dissolve: frame and clip paths are built once per key and shared. */
class DrawCachesTest {
    @Test fun anEqualKeyGetsTheSameInstanceAndBuildsOnce() {
        val cache = KeyedCache<String, Any>(capacity = 4)
        var built = 0
        val a = cache.get("tile") { built++; Any() }
        assertSame(a, cache.get("tile") { built++; Any() })
        assertEquals(1, built)
    }

    @Test fun theLeastRecentlyUsedKeyGoesFirst() {
        val cache = KeyedCache<Int, Any>(capacity = 2)
        val one = cache.get(1) { Any() }
        cache.get(2) { Any() }
        cache.get(1) { Any() } // 1 is now the most recent
        cache.get(3) { Any() } // pushes out 2
        assertEquals(2, cache.size)
        assertSame(one, cache.get(1) { Any() })
        var rebuilt = false
        cache.get(2) { rebuilt = true; Any() }
        assertTrue(rebuilt)
    }

    @Test fun equalShapesShareAPathAndSizesDoNot() {
        val s = Size(120f, 120f)
        assertEquals(PixelShapes.c4.pathKey(s, 2.625f, 0f), PixelCornerShape(1.dp, 4).pathKey(s, 2.625f, 0f))
        assertNotEquals(PixelShapes.c4.pathKey(s, 2.625f, 0f), PixelShapes.c4.pathKey(Size(120f, 121f), 2.625f, 0f))
        assertNotEquals(PixelShapes.c4.pathKey(s, 2.625f, 0f), PixelShapes.c2.pathKey(s, 2.625f, 0f))
        assertNotEquals(PixelShapes.c4.pathKey(s, 2.625f, 0f), PixelShapes.c4.pathKey(s, 2.625f, 3f))
        // A ring never answers for a plain outline of the same box.
        assertNotEquals(PixelShapes.c4.pathKey(s, 2.625f, 0f), PixelShapes.c4.ringKey(s, 2.625f, 0f, 0f))
        assertNotEquals(PixelShapes.c8Top.pathKey(s, 1f, 0f), PixelShapes.c8.pathKey(s, 1f, 0f))
    }

    @Test fun oneDissolvePathPerFrameAndSize() {
        val m = dissolveMask(0.5f, PokiMotion.dissolveFrames)!!
        assertEquals(DissolvePathKey(m, 4, 1080f, 2400f, 21f), DissolvePathKey(dissolveMask(0.5f, 4)!!, 4, 1080f, 2400f, 21f))
        assertNotEquals(DissolvePathKey(m, 4, 1080f, 2400f, 21f), DissolvePathKey(dissolveMask(0.75f, 4)!!, 4, 1080f, 2400f, 21f))
        assertNotEquals(DissolvePathKey(m, 4, 1080f, 2400f, 21f), DissolvePathKey(dissolveMask(1.5f, 4)!!, 4, 1080f, 2400f, 21f))
    }

    @Test fun theDissolveRunsCoverExactlyTheShownCells() {
        val frames = PokiMotion.dissolveFrames
        for (p in listOf(0.25f, 0.5f, 0.75f, 1.25f, 1.5f, 1.75f)) {
            val m = dissolveMask(p, frames)!!
            for (row in 0 until 8) {
                val runs = cellRuns(13) { col -> if (m.shows(col, row, frames)) 0 else -1 }.filter { it.index == 0 }
                for (col in 0 until 13) assertEquals("p=$p $col,$row", m.shows(col, row, frames), runs.any { col in it.from until it.to })
            }
        }
    }

    @Test fun surfacesAndBordersDrawFromTheSharedPaths() {
        val src = File("src/main/java/app/pokihelp/core/designsystem/PixelModifiers.kt").readText()
        assertFalse("pixelSurface builds paths per draw", Regex("""\.path\(""").containsMatchIn(src))
        assertTrue(src.contains("sharedRing") && src.contains("sharedPath"))
    }
}
