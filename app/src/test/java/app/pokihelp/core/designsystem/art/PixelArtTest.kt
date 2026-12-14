package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PixelArtTest {
    @Test fun allIconsAre16x16WithPaths() {
        assertEquals(41, PixelIcons.all.size)
        PixelIcons.all.forEach { (name, v) ->
            assertEquals(name, 16f, v.viewportWidth, 0f)
            assertEquals(name, 16f, v.viewportHeight, 0f)
            assertTrue(name, v.root.size >= 1)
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
}
