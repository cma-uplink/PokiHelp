package app.pokihelp.feature.update

import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.MascotFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The scout walking over the download bar: where he stands, which step he is on, and when he stops. */
class UpdateWalkerTest {
    @Test fun followsThePercentFromStartToEnd() {
        assertEquals(0, walkerX(walkerFraction(0), 300, 105))
        assertEquals(98, walkerX(walkerFraction(50), 300, 105)) // 195 * 0.5, rounded
        assertEquals(195, walkerX(walkerFraction(100), 300, 105)) // his right edge meets the bar's
    }

    @Test fun neverLeavesTheTrack() {
        assertEquals(195, walkerX(walkerFraction(140), 300, 105))
        assertEquals(0, walkerX(walkerFraction(-5), 300, 105))
        assertEquals(0, walkerX(1.5f, 80, 105)) // a track narrower than he is keeps him at the start
        assertEquals(195, walkerX(2f, 300, 105))
    }

    @Test fun unknownSizeStaysAtTheStart() {
        assertEquals(0f, walkerFraction(null))
    }

    @Test fun stepsEveryFrameAndLoops() {
        val ms = WALK_FRAME_MS
        assertEquals(listOf(0, 0, 1, 2, 3, 0, 1), listOf(0L, ms - 1, ms, 2 * ms, 3 * ms, 4 * ms, 5 * ms).map(::walkFrameAt))
        assertEquals(0, walkFrameAt(-40))
        assertEquals(4, BittoPose.Walking.frames)
    }

    @Test fun walksOnlyWhileBytesComeIn() {
        assertTrue(walkerWalking(40, 0, reduced = false))
        assertTrue(walkerWalking(null, WALK_STALL_MS - 1, reduced = false)) // unknown size: on the spot
        assertFalse(walkerWalking(40, WALK_STALL_MS, reduced = false))
        assertFalse(walkerWalking(100, 0, reduced = false))
        assertFalse(walkerWalking(40, 0, reduced = true))
    }

    @Test fun showsTheWalkThenTheLanternUpAtTheEnd() {
        assertEquals(MascotFrame(BittoPose.Walking, 2), walkerFrame(40, 2 * WALK_FRAME_MS, walking = true))
        assertEquals(MascotFrame(BittoPose.Walking, 0), walkerFrame(40, 2 * WALK_FRAME_MS, walking = false))
        assertEquals(MascotFrame(ARRIVED_POSE, 0), walkerFrame(100, 2 * WALK_FRAME_MS, walking = true))
        assertEquals(BittoPose.Celebrating, ARRIVED_POSE)
    }

    @Test fun arrivalHopsTwiceThenHoldsStill() {
        val n = ARRIVED_POSE.frames
        assertEquals(ARRIVAL_PLAYS * n * WALK_FRAME_MS, arrivalMs())
        assertEquals(1, arrivalFrameAt(WALK_FRAME_MS, reduced = false))
        assertEquals(n - 1, arrivalFrameAt(arrivalMs() - 1, reduced = false))
        for (ms in listOf(arrivalMs(), arrivalMs() + 1, 60_000L)) assertEquals("at $ms", 0, arrivalFrameAt(ms, reduced = false))
        for (ms in listOf(0L, WALK_FRAME_MS, 2 * WALK_FRAME_MS)) assertEquals("reduced at $ms", 0, arrivalFrameAt(ms, reduced = true))
    }
}
