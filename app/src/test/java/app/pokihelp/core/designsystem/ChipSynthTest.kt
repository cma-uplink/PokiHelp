package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChipSynthTest {
    private val events = Feedback.entries

    @Test fun sampleCountMatchesTheNoteLengths() {
        for (e in events) assertEquals(e.name, ChipSynth.notes(e).sumOf { ChipSynth.samplesFor(it.ms) }, ChipSynth.render(ChipSynth.notes(e)).size)
        assertEquals(4410, ChipSynth.render(ChipSynth.notes(Feedback.Success)).size) // 3 x 40ms + 80ms at 22050 Hz
        assertEquals(661, ChipSynth.render(ChipSynth.notes(Feedback.Tap)).size)
    }

    @Test fun noSamplePassesThePeakAndThePeakIsReached() {
        assertEquals(9830, ChipSynth.PEAK_SAMPLE) // 30% of full scale
        for (e in events) {
            val pcm = ChipSynth.render(ChipSynth.notes(e))
            assertTrue(e.name, pcm.all { abs(it.toInt()) <= ChipSynth.PEAK_SAMPLE })
            assertEquals(e.name, ChipSynth.PEAK_SAMPLE, pcm.maxOf { abs(it.toInt()) })
        }
    }

    @Test fun everyNoteStartsAndEndsNearSilence() {
        val near = ChipSynth.PEAK_SAMPLE / 20
        for (e in events) {
            val pcm = ChipSynth.render(ChipSynth.notes(e))
            var at = 0
            for (n in ChipSynth.notes(e)) {
                val len = ChipSynth.samplesFor(n.ms)
                assertTrue("${e.name} first", abs(pcm[at].toInt()) <= near)
                assertTrue("${e.name} last", abs(pcm[at + len - 1].toInt()) <= near)
                at += len
            }
        }
    }

    /** Share of positive samples in the note's full-volume middle, which is its duty cycle. */
    private fun highShare(note: ChipNote): Double {
        val pcm = ChipSynth.render(listOf(note))
        val mid = pcm.copyOfRange(ChipSynth.samplesFor(ChipSynth.ATTACK_MS), pcm.size - ChipSynth.samplesFor(ChipSynth.RELEASE_MS))
        return mid.count { it > 0 }.toDouble() / mid.size
    }

    @Test fun dutyCycleShowsInTheSignOfTheSamples() {
        assertEquals(0.25, highShare(ChipSynth.notes(Feedback.Tap).single()), 0.05)
        assertEquals(0.125, highShare(ChipSynth.notes(Feedback.Select).single()), 0.05)
        assertEquals(0.5, highShare(ChipSynth.notes(Feedback.Reject).first()), 0.05)
    }

    @Test fun stepSoundsAreRateLimitedTo40ms() {
        assertTrue(ChipSynth.stepAllowed(null, 0L))
        assertFalse(ChipSynth.stepAllowed(1_000_000_000L, 1_039_000_000L))
        assertTrue(ChipSynth.stepAllowed(1_000_000_000L, 1_040_000_000L))
    }
}
