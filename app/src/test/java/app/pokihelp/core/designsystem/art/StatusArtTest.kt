package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The 2.5D status marks: one drawing per grid, ink-ringed, with a side darker than the face it hangs from. */
class StatusArtTest {
    private val ink = VoxelIcons.INK.toArgb()

    @Test fun everyMarkHasA24GridTwin() {
        assertEquals(StatusArt.all(16).keys, PixelIconsMid.all.keys)
        PixelIconsMid.all.forEach { (name, mid) ->
            assertEquals(name, 24f, mid.viewportWidth, 0f)
            assertSame(name, mid, HdTwins.midOf(PixelIcons.all.getValue(name)))
            assertTrue(name, PixelIcons.isColoured(PixelIcons.all.getValue(name)) || PixelIcons.isShaded(PixelIcons.all.getValue(name)))
        }
    }

    /** On the 420dpi phone the 16dp box takes the 24 grid at 2x (48px, as the 16 grid at 3x); 24dp and 12dp take the 32 grid. */
    @Test fun pickUsesTheFinestTwinThatIsNotSmaller() {
        val warn = PixelIcons.warn
        assertSame(PixelIconsMid.all.getValue("warn"), HdTwins.pick(warn, 16f, 2.625f, nearest = true))
        assertSame(PixelIconsHd.all.getValue("warn"), HdTwins.pick(warn, 24f, 2.625f, nearest = true))
        assertSame(PixelIconsHd.all.getValue("warn"), HdTwins.pick(warn, 12f, 2.625f, nearest = true))
        assertSame(PixelIconsHd.all.getValue("warn"), HdTwins.pick(warn, 16f, 2f, nearest = true))
    }

    @Test fun marksAreInkRingedAndNotUpscales() {
        for (n in listOf(16, 24, 32)) StatusArt.all(n).forEach { (name, v) ->
            val px = v.pixels()
            assertEquals("$name@$n: fill outside the ink ring", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
            if (n > 16) assertFalse("$name@$n is a plain 2x upscale", px.isPlainUpscale())
        }
    }

    /** The side hangs below the face: under each face column's lowest pixel sits a darker side pixel. */
    @Test fun facesStandOnADarkerSide() {
        val px = StatusArt.warn(24).pixels()
        val gold = VoxelIcons.GOLD
        val faces = setOf(gold.h, gold.m, gold.l).map { it.toArgb() }
        val col = px[0].indices.first { x -> px.any { it[x] in faces } && x > 10 }
        val lowest = px.indices.last { px[it][col] in faces }
        val below = px[lowest + 1][col]
        assertTrue("side under the face", below != 0 && below != ink && below !in faces)
    }

    /** Spec F5: the check, cross, info and stat arrows are flat pixel marks: their ramp and an ink ring, no side under them. */
    @Test fun actionMarksAreFlat() {
        val flat = mapOf(
            "check" to VoxelIcons.GREEN, "cross" to VoxelIcons.RED, "info" to VoxelIcons.BLUE, "arrowUp" to StatusArt.SHADE, "arrowDown" to StatusArt.SHADE,
        )
        for (n in listOf(16, 24, 32)) flat.forEach { (name, r) ->
            val allowed = listOf(VoxelIcons.INK, r.h, r.m, r.l, VoxelIcons.CRT).map { it.toArgb() }.toSet()
            assertEquals("$name@$n: colours beyond the ramp", emptySet<Int>(), StatusArt.all(n).getValue(name).pixels().colours() - allowed)
        }
    }

    /** The shapes themselves are mirror-exact about the face box's centre (the side and the light make the art lopsided). */
    @Test fun faceMasksAreMirrored() {
        for (n in listOf(16, 24, 32)) {
            val b = StatusArt.Box(n)
            val masks = mapOf("triangle" to StatusArt.triangle(b), "shield" to StatusArt.shield(b), "arrow" to StatusArt.arrowUpMask(b))
            masks.forEach { (name, m) ->
                for (y in 0 until n) for (x in b.x0..b.x1) assertEquals("$name@$n ($x, $y)", m(x, y), m(b.x0 + b.x1 - x, y))
            }
        }
    }

    /** On the 32 grid the marks keep the HD icons' 1px clear margin, side and ring included. */
    @Test fun hdMarksKeepTheMargin() {
        StatusArt.all(32).forEach { (name, v) ->
            val b = v.pixels().bounds()!!
            assertTrue("$name: ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
        }
    }
}
