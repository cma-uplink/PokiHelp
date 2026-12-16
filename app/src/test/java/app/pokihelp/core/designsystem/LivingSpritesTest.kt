package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.art.BittoPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LivingSpritesTest {
    @Test fun blinkGapsStayBetween2500And5000Ms() {
        val r = Random(7)
        val gaps = List(2000) { blinkGapMs(r) }
        assertTrue(gaps.all { it in 2500L..5000L })
        assertTrue(gaps.min() < 2700L && gaps.max() > 4800L) // the whole range is used
    }

    @Test fun groundShadowIsCentredAndTwoDpNarrowerWhileUp() {
        assertEquals(40f to 120f, groundShadowSpan(200f, 5f, up = false))
        assertEquals(43f to 115f, groundShadowSpan(200f, 5f, up = true))
    }

    @Test fun onlyOpenEyedPosesBlink() {
        assertEquals(setOf(BittoPose.Idle, BittoPose.Thinking, BittoPose.Searching), BittoPose.entries.filter { it.blinks }.toSet())
    }
}
