package app.pokihelp.feature.teams.page

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Item 14: the held member lifts, the slot under it shows the swap live, and the drop settles in steps.
class SlotDragTest {
    @Test fun onlyTheSlotUnderTheFingerMoves() {
        // Slot 1 held over slot 4: slot 4 slides three cells left into slot 1's place; the rest stay.
        assertEquals(-3, swapPreviewShift(slot = 4, from = 1, over = 4))
        assertEquals(listOf(0, 0, 0, 0, 0), listOf(0, 2, 3, 5, 1).map { swapPreviewShift(it, from = 1, over = 4) })
    }

    @Test fun overItsOwnSlotNothingMoves() = assertEquals(List(6) { 0 }, (0 until 6).map { swapPreviewShift(it, from = 2, over = 2) })

    @Test fun aDropSettlesOnTheTargetCell() {
        assertEquals(180f, settleOffset(from = 1, to = 4, cellW = 60f, rtl = false))
        assertEquals(-60f, settleOffset(from = 3, to = 2, cellW = 60f, rtl = false))
        assertEquals(0f, settleOffset(from = 2, to = 2, cellW = 60f, rtl = false))
    }

    @Test fun rightToLeftMirrorsTheSettle() = assertEquals(-180f, settleOffset(from = 1, to = 4, cellW = 60f, rtl = true))

    // Crossing a slot: the drop target the finger is over changes by one cell at the half-way point.
    @Test fun aSlotIsCrossedHalfWayIntoIt() {
        assertEquals(1, dropTarget(1, 29f, 60f))
        assertEquals(2, dropTarget(1, 31f, 60f))
    }

    @Test fun liftedNotHuge() = assertTrue(LIFT_SCALE in 1.05f..1.2f)

    // Feedback goes through the settings-aware path: a tick per slot crossed and Success on a drop that moves.
    @Test fun dragFeedbackFollowsTheSettings() {
        val src = File("src/main/java/app/pokihelp/feature/teams/page/TeamCards.kt").readText()
        assertFalse("LocalHapticFeedback" in src)
        assertTrue("rememberFeedback()" in src && "Feedback.Step" in src && "Feedback.Success" in src)
        assertTrue("Move to slot" in src) // the accessibility actions stay
        assertTrue("if (reduced) snap()" in src)
    }
}
