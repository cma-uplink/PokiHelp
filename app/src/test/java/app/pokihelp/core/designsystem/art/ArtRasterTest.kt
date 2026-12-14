package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtRasterTest {
    private val r = Color.Red.toArgb()
    private val b = Color.Blue.toArgb()

    @Test fun pixelsReadBackTheGrid() {
        val v = PixelArt.grid("t", listOf("ab.", ".ba"), mapOf('a' to Color.Red, 'b' to Color.Blue))
        val px = v.pixels()
        assertTrue(px.sameAs(arrayOf(intArrayOf(r, b, 0), intArrayOf(0, b, r))))
        assertEquals(setOf(r, b), px.colours())
        assertEquals(listOf(0, 0, 2, 1), px.bounds()!!.toList())
    }

    @Test fun plainUpscaleIsDetected() {
        val p = mapOf('a' to r, 'b' to b)
        assertTrue(charGrid(listOf("aabb", "aabb"), p).isPlainUpscale())
        assertFalse(charGrid(listOf("aabb", "abbb"), p).isPlainUpscale())
    }

    @Test fun unoutlinedFindsFillTouchingClear() {
        val p = mapOf('k' to b, 'h' to r)
        assertEquals(emptyList<Pair<Int, Int>>(), charGrid(listOf(".k.", "khk", ".k."), p).unoutlined(b))
        assertEquals(listOf(1 to 1), charGrid(listOf(".k.", "kh.", ".k."), p).unoutlined(b))
    }

    @Test fun hairlinesFindOnePixelLinesOnly() {
        val p = mapOf('#' to r)
        assertEquals(emptyList<Pair<Int, Int>>(), charGrid(listOf("##.", "##.", "..."), p).hairlines())
        assertEquals(listOf(0 to 0, 1 to 0, 2 to 0), charGrid(listOf("###", "...", "..."), p).hairlines())
    }

    @Test fun cropMirrorAndTranspose() {
        val px = charGrid(listOf("....", ".#..", ".##.", "...."), mapOf('#' to r))
        assertTrue(px.crop().sameAs(arrayOf(intArrayOf(r, 0), intArrayOf(r, r))))
        assertTrue(px.crop().mirrorX().sameAs(arrayOf(intArrayOf(0, r), intArrayOf(r, r))))
        assertTrue(px.crop().flipY().sameAs(arrayOf(intArrayOf(r, r), intArrayOf(r, 0))))
        assertTrue(px.crop().transposed().sameAs(arrayOf(intArrayOf(r, r), intArrayOf(0, r))))
    }
}
