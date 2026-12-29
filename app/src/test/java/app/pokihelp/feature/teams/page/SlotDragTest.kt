package app.pokihelp.feature.teams.page

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Item 14, T2b: the held member grows, the slot under it gets an edge, and the drop settles in steps.
class SlotDragTest {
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

    @Test fun aHeldMemberGrowsTo56() = assertEquals(56f, stripSprite(328f, StripPlace.ROW) + LIFT_GROW.value)

    // Feedback goes through the settings-aware path: a tick per slot crossed and Success on a drop that moves.
    @Test fun dragFeedbackFollowsTheSettings() {
        val src = File("src/main/java/app/pokihelp/feature/teams/page/TeamCards.kt").readText()
        assertFalse("LocalHapticFeedback" in src)
        assertTrue("rememberFeedback()" in src && "Feedback.LongPress" in src && "Feedback.Step" in src && "Feedback.Success" in src)
        assertTrue("Move left" in src && "Move right" in src) // the accessibility actions stay
        assertTrue("if (reduced) snap()" in src)
    }
}
