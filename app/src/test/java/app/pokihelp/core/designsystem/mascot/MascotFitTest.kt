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
        assertTrue(mascotSpotFits(336f, 1.0f)) // 280 for content + 8 gap + 48 spot
        assertFalse(mascotSpotFits(335f, 1.0f))
        assertFalse(mascotSpotFits(411f, 2.0f)) // 560dp of scaled content can't share a phone's row
        assertTrue(mascotSpotFits(600f, 2.0f))
    }

    @Test fun aHeldCueWaitsForSettledData() {
        val hold = MascotCueHold()
        val proud = MascotCue(BittoPose.Proud, MascotMoment.GRADE_PROUD)
        val determined = MascotCue(BittoPose.Determined, MascotMoment.WEAKNESS)
        assertNull("nothing settled yet: no spot", hold.cue(proud, settled = false))
        assertEquals(determined, hold.cue(determined, settled = true))
        assertEquals("half-updated data keeps the last settled cue", determined, hold.cue(proud, settled = false))
        assertEquals(proud, hold.cue(proud, settled = true))
    }
}
