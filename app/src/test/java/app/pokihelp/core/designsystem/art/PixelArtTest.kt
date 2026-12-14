package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PixelArtTest {
    @Test fun allIconsAre16x16WithPaths() {
        assertEquals(46, PixelIcons.all.size) // 41 + the nature arrows + the ×4, ×¼ and immune marks
        PixelIcons.all.forEach { (name, v) ->
            assertEquals(name, 16f, v.viewportWidth, 0f)
            assertEquals(name, 16f, v.viewportHeight, 0f)
            assertTrue(name, v.root.size >= 1)
        }
    }

    /** HD spec H2 ruling 1: every icon keeps its 16 grid for small boxes and has a 32-grid twin for the boxes where it is not smaller. */
    @Test fun everyIconHasA16AndA32Grid() {
        assertEquals(PixelIcons.all.keys, PixelIconsHd.all.keys)
        PixelIcons.all.forEach { (name, small) ->
            assertEquals(name, 16f, small.viewportWidth, 0f)
            val hd = PixelIconsHd.all.getValue(name)
            assertEquals(name, 32f, hd.viewportWidth, 0f)
            assertEquals(name, 32f, hd.viewportHeight, 0f)
            assertTrue(name, hd.root.size >= 1)
            assertSame(name, hd, HdTwins.of(small))
        }
    }

    @Test fun bittoPosesAre24x24() {
        assertEquals(10, Bitto.all.size)
        (Bitto.all + Bitto.idleBlink + Bitto.thinkingBlink + Bitto.searchingBlink).forEach {
            assertEquals(24f, it.viewportWidth, 0f)
            assertEquals(24f, it.viewportHeight, 0f)
            assertTrue(it.root.size >= 1)
        }
    }

    @Test fun bittoPosesAreAllDifferent() {
        fun sig(v: ImageVector) = v.root.filterIsInstance<VectorPath>().map { it.pathData }
        val sigs = (Bitto.all + Bitto.idleBlink + Bitto.thinkingBlink + Bitto.searchingBlink).map(::sig)
        assertEquals(sigs.size, sigs.toSet().size)
    }

    @Test fun everyPoseHasItsOwnArt() {
        assertEquals(Bitto.all.size, BittoPose.entries.map { it.art }.toSet().size)
    }

    @Test fun spriteSlotSizes() {
        assertEquals(24f, SpriteSlotArt.silhouette.viewportWidth, 0f)
        PedestalSize.entries.forEach {
            val v = SpriteSlotArt.pedestal(it, Color.Red, Color.Blue, Color.White)
            assertEquals(it.width.toFloat(), v.viewportWidth, 0f)
            assertEquals(8f, v.viewportHeight, 0f)
        }
    }

    @Test fun gridRejectsUnequalRows() {
        try {
            PixelArt.grid("bad", listOf("##", "#"), mapOf('#' to Color.Black))
            fail("expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test fun integerScale() {
        assertEquals(5, PixelArt.integerScale(16, 32f, 2.625f))
        assertEquals(1, PixelArt.integerScale(16, 8f, 1f))
        assertEquals(1, PixelArt.integerScale(16, 0f, 3f))
        assertEquals(4, PixelArt.integerScale(16, 64f, 1f))
        assertEquals(2, PixelArt.integerScale(16, 32f, 1f))
    }

    @Test fun iconNamesMatchArtList() {
        assertEquals("star-filled", PixelIcons.starFilled.name)
        assertEquals("cloud-off", PixelIcons.cloudOff.name)
    }

    @Test fun nearestScaleRoundsToAWholeNumber() {
        assertEquals(3, PixelArt.nearestScale(16, 16f, 2.625f)) // 42px -> 48px
        assertEquals(2, PixelArt.nearestScale(16, 16f, 2f))
        assertEquals(1, PixelArt.nearestScale(16, 16f, 1f))
        assertEquals(4, PixelArt.nearestScale(16, 24f, 2.625f))
        assertEquals(1, PixelArt.nearestScale(16, 4f, 1f)) // never 0
    }

    @Test fun newGlyphNames() {
        assertEquals("chevron-up", PixelIcons.chevronUp.name)
        assertEquals("eye-off", PixelIcons.eyeOff.name)
    }

    @Test fun iconCentresOnTheGridItIsGiven() {
        val v = PixelArt.icon("t", listOf("##"), PixelArt.ICON_GRID)
        assertEquals(32f, v.viewportWidth, 0f)
        assertEquals(listOf(15, 15, 16, 15), v.pixels().bounds()!!.toList())
        assertEquals(16f, PixelArt.icon("t", listOf("##")).viewportWidth, 0f) // the default stays the 16 grid
    }

    @Test fun strokeShapeDrawsAnEdgeOfTheGivenWidth() {
        assertEquals(
            listOf("######", "######", "##..##", "##..##", "######", "######"),
            PixelArt.strokeShape(6, 6, 2) { _, _ -> true },
        )
    }

    /** Plan ruling 9: dilate(rows, 2) is the 16-grid bold stroke, which stays as it is. */
    @Test fun dilateGrowsByNMinusOne() {
        assertEquals(listOf("###", "###", "###"), PixelArt.dilate(listOf("#"), 3))
        assertEquals(listOf("###.", "####", "####", ".###"), PixelArt.dilate(listOf("#.", ".#"), 3))
        assertEquals(PixelIcons.bold(listOf("#.", ".#")), PixelArt.dilate(listOf("#.", ".#"), 2))
    }

    @Test fun drawnPxFollowsEachScaleRule() {
        assertEquals(48, PixelArt.drawnPx(16, 16f, 2.625f, nearest = true)) // today's 16dp glyph: 18.3dp
        assertEquals(32, PixelArt.drawnPx(32, 16f, 2.625f, nearest = true)) // a 32-grid there would be 12.2dp
        assertEquals(120, PixelArt.drawnPx(24, 48f, 2.625f, nearest = false)) // today's empty-state Bitto
        assertEquals(96, PixelArt.drawnPx(48, 48f, 2.625f, nearest = false))
    }

    /** Spec ruling 1 for PixelIcon (nearest whole scale): a 16-grid icon and its 32-grid twin in a 16dp and a 24dp box. */
    @Test fun gridChoiceForGlyphs() {
        // density to (HD in the 16dp box, HD in the 24dp box)
        mapOf(2f to (true to false), 2.625f to (false to true), 3f to (false to true), 3.5f to (true to false)).forEach { (d, want) ->
            assertEquals("16dp at $d", want.first, PixelArt.useHd(16, 32, 16f, d, nearest = true))
            assertEquals("24dp at $d", want.second, PixelArt.useHd(16, 32, 24f, d, nearest = true))
        }
    }

    /** Spec ruling 1 for PixelImage (largest whole scale that fits): a 16dp glyph box, and Bitto's 48dp and 24dp boxes. */
    @Test fun gridChoiceForImages() {
        // density to (HD glyph in 16dp, HD Bitto in 48dp, HD Bitto in 24dp)
        mapOf(
            2f to Triple(true, true, true), 2.625f to Triple(true, false, true),
            3f to Triple(false, true, false), 3.5f to Triple(false, false, false),
        ).forEach { (d, want) ->
            assertEquals("glyph 16dp at $d", want.first, PixelArt.useHd(16, 32, 16f, d, nearest = false))
            assertEquals("Bitto 48dp at $d", want.second, PixelArt.useHd(24, 48, 48f, d, nearest = false))
            assertEquals("Bitto 24dp at $d", want.third, PixelArt.useHd(24, 48, 24f, d, nearest = false))
        }
    }

    /** Spec ruling 1: wherever the twin is chosen it is at least today's size and within today's overhang. */
    @Test fun theChoiceNeverShrinksArt() {
        for (d in listOf(1f, 1.5f, 2f, 2.625f, 2.75f, 3f, 3.5f, 4f)) for (box in listOf(16f, 24f, 32f, 48f, 72f))
            for (nearest in listOf(true, false)) for ((s, h) in listOf(16 to 32, 24 to 48)) {
                if (!PixelArt.useHd(s, h, box, d, nearest)) continue
                val hd = PixelArt.drawnPx(h, box, d, nearest)
                assertTrue("$s->$h ${box}dp at $d", hd >= PixelArt.drawnPx(s, box, d, nearest))
                assertTrue("$s->$h ${box}dp at $d overhangs", hd <= box * d + (if (nearest) s / 2f else 0f) + 1e-3f)
            }
    }
}
