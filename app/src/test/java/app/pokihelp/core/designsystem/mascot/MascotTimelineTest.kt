package app.pokihelp.core.designsystem.mascot

import app.pokihelp.core.designsystem.art.BittoPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotTimelineTest {
    private val idle = MascotFrame(BittoPose.Idle, 0)

    @Test fun reactionPlaysThreeLoopsThenSettles() {
        val n = BittoPose.Cheering.frames
        fun at(ms: Long) = mascotFrameAt(BittoPose.Cheering, ms, MascotSetting.LIVELY, reduced = false)
        assertEquals(MascotFrame(BittoPose.Cheering, 0), at(0))
        assertEquals(MascotFrame(BittoPose.Cheering, 1 % n), at(160))
        assertEquals(MascotFrame(BittoPose.Cheering, n - 1), at(3L * n * 160 - 1))
        for (ms in listOf(3L * n * 160, 3L * n * 160 + 1, 60_000L)) assertEquals("at $ms", idle, at(ms))
    }

    @Test fun quietNeverPlaysReactions() {
        for (pose in BittoPose.entries) for (ms in listOf(0L, 160L, 999L, 60_000L)) {
            assertEquals("$pose at $ms", idle, mascotFrameAt(pose, ms, MascotSetting.QUIET, reduced = false))
        }
    }

    @Test fun reducedMotionHoldsOneFrame() {
        for (pose in BittoPose.entries) for (ms in listOf(0L, 160L, 320L, 60_000L)) {
            assertEquals("$pose at $ms", MascotFrame(pose, 0), mascotFrameAt(pose, ms, MascotSetting.LIVELY, reduced = true))
        }
    }

    @Test fun anEmptyStatePlaysItsPoseThenRestsOnIt() {
        val pose = BittoPose.Offline
        fun at(ms: Long, setting: MascotSetting = MascotSetting.LIVELY) = mascotFrameAt(pose, ms, setting, reduced = false, rest = pose)
        assertEquals(MascotFrame(pose, 1), at(160))
        assertEquals(MascotFrame(pose, 0), at(3L * pose.frames * 160))
        assertEquals(MascotFrame(pose, 0), at(160, MascotSetting.QUIET))
    }

    @Test fun idleIsAtRest() {
        for (ms in listOf(0L, 160L, 320L)) assertEquals(idle, mascotFrameAt(BittoPose.Idle, ms, MascotSetting.LIVELY, reduced = false))
        assertFalse(mascotPlaying(BittoPose.Idle, 0, MascotSetting.LIVELY, reduced = false))
    }

    @Test fun theTickerStopsOnceSettled() {
        val end = 3L * BittoPose.Cheering.frames * 160
        assertTrue(mascotPlaying(BittoPose.Cheering, end - 1, MascotSetting.LIVELY, reduced = false))
        assertFalse(mascotPlaying(BittoPose.Cheering, end, MascotSetting.LIVELY, reduced = false))
        assertFalse(mascotPlaying(BittoPose.Cheering, 0, MascotSetting.LIVELY, reduced = true))
        assertFalse(mascotPlaying(BittoPose.Cheering, 0, MascotSetting.QUIET, reduced = false))
    }

    @Test fun sameMoodDoesNotReplay() {
        val clock = MascotCueClock()
        assertEquals(100L, clock.onCue(BittoPose.Cheering, 100))
        assertEquals(100L, clock.onCue(BittoPose.Cheering, 900))
        assertEquals(100L, clock.onCue(BittoPose.Cheering, 5_000))
        assertEquals(6_000L, clock.onCue(BittoPose.Worried, 6_000))
        assertEquals(7_000L, clock.onCue(BittoPose.Cheering, 7_000))
    }

    @Test fun dizzyNeedsSevenFastTaps() {
        val fast = TapCounter()
        assertEquals(listOf(false, false, false, false, false, false, true), (0 until 7).map { fast.tap(it * 400L) })
        assertFalse("it resets after triggering", fast.tap(2_800))

        val six = TapCounter()
        assertTrue((0 until 6).none { six.tap(it * 400L) })

        val slow = TapCounter()
        assertTrue((0 until 7).none { slow.tap(it * 3_500L / 6) })
    }

    @Test fun onlyBubblesSpeak() {
        assertNull(mascotSpoken(null))
        assertEquals("Hi", mascotSpoken("Hi"))
    }

    @Test fun tapPlaysAreShort() {
        assertEquals(MascotFrame(BittoPose.Surprised, 0), MascotAct.FLASH.frameAt(159, reduced = false))
        assertNull(MascotAct.FLASH.frameAt(160, reduced = false))
        val happy = BittoPose.Happy.frames
        assertEquals(MascotFrame(BittoPose.Happy, 1), MascotAct.PET.frameAt(160, reduced = false))
        assertNull("one loop", MascotAct.PET.frameAt(happy * 160L, reduced = false))
        assertEquals(MascotFrame(BittoPose.Confused, 0), MascotAct.DIZZY.frameAt(160, reduced = true))
        val confused = BittoPose.Confused.frames * 160L
        assertEquals("loop 2 starts", MascotFrame(BittoPose.Confused, 0), MascotAct.DIZZY.frameAt(confused, reduced = false))
        assertEquals(1440L, MascotAct.DIZZY.durationMs)
        assertNull("three loops", MascotAct.DIZZY.frameAt(MASCOT_LOOPS * confused, reduced = false))
    }

    @Test fun quietBeatsReducedMotion() {
        for (setting in listOf(MascotSetting.QUIET, MascotSetting.OFF)) for (pose in BittoPose.entries) {
            assertEquals("$setting $pose", idle, mascotFrameAt(pose, 0, setting, reduced = true))
        }
    }

    @Test fun noFlashUnderReducedMotion() {
        for (ms in listOf(0L, 80L, 159L)) assertNull(MascotAct.FLASH.frameAt(ms, reduced = true))
        assertEquals(MascotFrame(BittoPose.Happy, 0), MascotAct.PET.frameAt(160, reduced = true))
    }

    @Test fun autoLineOnlyForCueChangesSeenWhileComposed() {
        val ko = MascotCue(BittoPose.Cheering, MascotMoment.CALC_KO)
        val walled = MascotCue(BittoPose.Proud, MascotMoment.CALC_WALLED)
        val quiet = MascotCue(BittoPose.Idle, null)
        // The first cue a player sees started before it: a tab return, a restored calc or a list item coming back.
        val gate = MascotLineGate()
        assertNull(gate.onCue(ko, lively = true))
        assertNull("same mood again", gate.onCue(ko, lively = true))
        assertEquals(MascotMoment.CALC_WALLED, gate.onCue(walled, lively = true))
        assertNull("no moment, no line", gate.onCue(quiet, lively = true))
        assertEquals(MascotMoment.CALC_KO, gate.onCue(ko, lively = true))
        // A change under Quiet says nothing, and switching to Lively later doesn't say the stale line.
        val switched = MascotLineGate()
        assertNull(switched.onCue(ko, lively = false))
        assertNull(switched.onCue(walled, lively = false))
        assertNull(switched.onCue(walled, lively = true))
        assertEquals(MascotMoment.CALC_KO, switched.onCue(ko, lively = true))
    }

    @Test fun theTailPointsAtTheSpot() {
        assertEquals(176f, bubbleTailX(widthPx = 200f, spotPx = 48f, alignEnd = true))
        assertEquals(100f, bubbleTailX(widthPx = 200f, spotPx = 48f, alignEnd = false))
        assertEquals("a bubble narrower than the spot centres it", 20f, bubbleTailX(widthPx = 40f, spotPx = 48f, alignEnd = true))
    }

    @Test fun timingValuesMatchThePlan() {
        assertEquals(160L, MASCOT_FRAME_MS)
        assertEquals(4_000L, MASCOT_BUBBLE_MS)
        assertEquals(3_000L, TapCounter().window)
        assertEquals(7, TapCounter().needed)
    }
}
