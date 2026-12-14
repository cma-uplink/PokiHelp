package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.art
import app.pokihelp.core.designsystem.art.blinkArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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

    @Test fun onlyOpenEyedPosesBlinkAndEachBlinkIsItsOwnFrame() {
        assertEquals(setOf(BittoPose.Idle, BittoPose.Thinking, BittoPose.Searching), BittoPose.entries.filter { it.blinkArt != null }.toSet())
        BittoPose.entries.forEach { p -> p.blinkArt?.let { assertNotEquals(p.name, p.art, it) } }
    }
}
