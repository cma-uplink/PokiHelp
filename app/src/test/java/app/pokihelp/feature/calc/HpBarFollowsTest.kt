package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Test

// Item 12: the HP bar follows the counting headline %, so both finish together.
class HpBarFollowsTest {
    private val seg = HpSegments(safe = 0.40, rollEnd = 0.55) // 45-60% damage from full HP

    @Test fun beforeTheCountTheBarIsFull() {
        val s = hpSegmentsShown(seg, top = 1.0, finalMin = 45.0, finalMax = 60.0, shownMin = 0.0, shownMax = 0.0)
        assertEquals(1.0, s.safe, 1e-9)
        assertEquals(1.0, s.rollEnd, 1e-9)
    }

    @Test fun halfwayTheBarIsHalfwayToo() {
        val s = hpSegmentsShown(seg, 1.0, 45.0, 60.0, 22.5, 30.0)
        assertEquals(0.70, s.safe, 1e-9)
        assertEquals(0.775, s.rollEnd, 1e-9)
    }

    @Test fun whenTheCountEndsTheBarIsTheResult() = assertEquals(seg, hpSegmentsShown(seg, 1.0, 45.0, 60.0, 45.0, 60.0))

    @Test fun aHurtTargetStartsFromItsOwnHp() {
        val hurt = HpSegments(0.10, 0.25) // 50% HP left before the hit
        val s = hpSegmentsShown(hurt, top = 0.5, finalMin = 25.0, finalMax = 40.0, shownMin = 0.0, shownMax = 0.0)
        assertEquals(0.5, s.safe, 1e-9)
        assertEquals(0.5, s.rollEnd, 1e-9)
    }

    @Test fun aGlideBetweenResultsStaysInsideTheBar() {
        // From a 90-100% result down to 45-60%: the shown numbers start at the old ones.
        val s = hpSegmentsShown(seg, 1.0, 45.0, 60.0, 90.0, 100.0)
        assertEquals(0.0, s.safe, 1e-9)
        assertEquals(0.10, s.rollEnd, 1e-9)
    }
}
