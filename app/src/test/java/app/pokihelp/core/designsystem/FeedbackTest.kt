package app.pokihelp.core.designsystem

import android.view.HapticFeedbackConstants.CLOCK_TICK
import android.view.HapticFeedbackConstants.CONFIRM
import android.view.HapticFeedbackConstants.LONG_PRESS
import android.view.HapticFeedbackConstants.REJECT
import android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
import android.view.HapticFeedbackConstants.SEGMENT_TICK
import android.view.HapticFeedbackConstants.TOGGLE_OFF
import android.view.HapticFeedbackConstants.TOGGLE_ON
import android.view.HapticFeedbackConstants.VIRTUAL_KEY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedbackTest {
    /** The constant for [e] at API 26, 29, 30, 33, 34 and 36: each edge of the spec §3.2 table. */
    private fun row(e: Feedback) = listOf(26, 29, 30, 33, 34, 36).map { hapticFor(e, it) }

    @Test fun tapIsAlwaysVirtualKey() = assertEquals(List(6) { VIRTUAL_KEY }, row(Feedback.Tap))

    @Test fun togglesStepUpByApiLevel() {
        assertEquals(listOf(VIRTUAL_KEY, VIRTUAL_KEY, CONFIRM, CONFIRM, TOGGLE_ON, TOGGLE_ON), row(Feedback.ToggleOn))
        assertEquals(listOf(VIRTUAL_KEY, VIRTUAL_KEY, REJECT, REJECT, TOGGLE_OFF, TOGGLE_OFF), row(Feedback.ToggleOff))
    }

    @Test fun ticksUseSegmentTicksFrom34() {
        assertEquals(listOf(CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, SEGMENT_TICK, SEGMENT_TICK), row(Feedback.Select))
        assertEquals(
            listOf(CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, SEGMENT_FREQUENT_TICK, SEGMENT_FREQUENT_TICK),
            row(Feedback.Step),
        )
    }

    @Test fun outcomesFallBackToLongPressBefore30() {
        assertEquals(listOf(LONG_PRESS, LONG_PRESS, CONFIRM, CONFIRM, CONFIRM, CONFIRM), row(Feedback.Success))
        assertEquals(listOf(LONG_PRESS, LONG_PRESS, REJECT, REJECT, REJECT, REJECT), row(Feedback.Reject))
    }

    @Test fun selectFiresOnlyWhenTheChoiceChanges() {
        assertNull(selectFeedback(alreadySelected = true))
        assertEquals(Feedback.Select, selectFeedback(alreadySelected = false))
    }

    @Test fun toggleFollowsTheNewState() {
        assertEquals(Feedback.ToggleOn, toggleFeedback(nowOn = true))
        assertEquals(Feedback.ToggleOff, toggleFeedback(nowOn = false))
    }
}
