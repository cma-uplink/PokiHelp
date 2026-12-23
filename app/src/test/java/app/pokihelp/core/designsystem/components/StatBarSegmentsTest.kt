package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.components.BarSegmentKind.BASE
import app.pokihelp.core.designsystem.components.BarSegmentKind.NATURE_DOWN
import app.pokihelp.core.designsystem.components.BarSegmentKind.NATURE_UP
import app.pokihelp.core.designsystem.components.BarSegmentKind.SP
import org.junit.Test
import org.junit.Assert.assertEquals

class StatBarSegmentsTest {
    private fun kinds(l: List<BarSegment>) = l.map { it.kind }

    @Test fun neutralZeroSpIsOneBaseSegment() {
        val s = statBarSegments(150, 150, 150, 300)
        assertEquals(listOf(BarSegment(BASE, 0f, 0.5f)), s)
    }

    @Test fun spGainFollowsBaseInGreen() {
        val s = statBarSegments(150, 180, 180, 300)
        assertEquals(listOf(BarSegment(BASE, 0f, 0.5f), BarSegment(SP, 0.5f, 0.6f)), s)
    }

    @Test fun raisingNatureAddsGainPastTheSp() {
        val s = statBarSegments(150, 150, 165, 300)
        assertEquals(listOf(BASE, NATURE_UP), kinds(s))
        assertEquals(0.55f, s.last().to)
    }

    @Test fun loweringNatureEndsAtTheLoweredValueThenShowsTheLoss() {
        val s = statBarSegments(150, 150, 135, 300)
        assertEquals(listOf(BarSegment(BASE, 0f, 0.45f), BarSegment(NATURE_DOWN, 0.45f, 0.5f)), s)
    }

    @Test fun spPlusRaisingNature() {
        assertEquals(listOf(BASE, SP, NATURE_UP), kinds(statBarSegments(150, 182, 200, 255)))
    }

    @Test fun spPlusLoweringNatureKeepsTheSpPartBelowTheLoweredEnd() {
        val s = statBarSegments(150, 182, 163, 255)
        assertEquals(listOf(BASE, SP, NATURE_DOWN), kinds(s))
        assertEquals(163f / 255, s[1].to)
        assertEquals(182f / 255, s[2].to)
    }

    @Test fun loweredBelowZeroSpDropsTheSpSegment() {
        assertEquals(listOf(BASE, NATURE_DOWN), kinds(statBarSegments(150, 182, 140, 255)))
    }

    @Test fun aStatPastTheBarEndIsClampedToTheBar() {
        val s = statBarSegments(255, 282, 310, 300)
        assertEquals(1f, s.last().to)
        assertEquals(listOf(BASE, SP, NATURE_UP), kinds(s))
    }

    @Test fun hpWithSpHasNoNatureSegments() {
        assertEquals(listOf(BASE, SP), kinds(statBarSegments(183, 215, 215, 300)))
    }
}
