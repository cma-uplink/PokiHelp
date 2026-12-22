package app.pokihelp.core.designsystem.mascot

import app.pokihelp.core.designsystem.art.BittoPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotFitTest {
    @Test fun spotDropsWhenTooNarrow() {
        assertFalse(mascotSpotFits(320f, 2.0f))
        assertTrue(mascotSpotFits(411f, 1.0f))
        assertTrue(mascotSpotFits(411f, 1.3f))
    }

    @Test fun spotNeedsItsContentRoomAtEveryScale() {
        assertTrue(mascotSpotFits(335f, 1.0f))
        assertTrue(mascotSpotFits(256f, 1.0f)) // 200 for content + 8 gap + 48 spot
        assertFalse(mascotSpotFits(255f, 1.0f))
        assertTrue("a 360dp phone's calc row at default text", mascotSpotFits(300f, 1.0f))
        assertFalse("the same row at 1.3x", mascotSpotFits(300f, 1.3f))
        assertFalse(mascotSpotFits(411f, 2.0f)) // 400dp of scaled content can't share a phone's row
        assertTrue(mascotSpotFits(456f, 2.0f))
        assertFalse("a host may ask for more room", mascotSpotFits(300f, 1.0f, minContentDp = 260f))
    }

    @Test fun aHeldCueWaitsForSettledData() {
        val proud = MascotCue(BittoPose.Proud, MascotMoment.GRADE_PROUD)
        val determined = MascotCue(BittoPose.Determined, MascotMoment.WEAKNESS)
        assertNull("nothing settled yet: no spot", mascotHeldCue(proud, settled = false, last = null))
        assertEquals(determined, mascotHeldCue(determined, settled = true, last = null))
        assertEquals("half-updated data keeps the last settled cue", determined, mascotHeldCue(proud, settled = false, last = determined))
        assertEquals(proud, mascotHeldCue(proud, settled = true, last = determined))
    }
}
