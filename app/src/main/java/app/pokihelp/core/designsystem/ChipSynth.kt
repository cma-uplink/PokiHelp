package app.pokihelp.core.designsystem

import kotlin.math.roundToInt

/** One square-wave note: [hz], [ms] long, high for [duty] of each period (0.125, 0.25 or 0.5). */
data class ChipNote(val hz: Int, val ms: Int, val duty: Float = 0.25f)

/** Renders the spec §3.3 blips to 16-bit mono PCM. Pure: no Android, so it is unit tested. */
object ChipSynth {
    const val SAMPLE_RATE = 22050
    const val ATTACK_MS = 2
    const val RELEASE_MS = 6
    const val STEP_GAP_MS = 40

    /** 30% of full scale. */
    val PEAK_SAMPLE: Int = (Short.MAX_VALUE * 0.3f).roundToInt()

    fun samplesFor(ms: Int): Int = SAMPLE_RATE * ms / 1000

    fun notes(event: Feedback): List<ChipNote> = when (event) {
        Feedback.Tap -> listOf(ChipNote(880, 30, 0.25f))
        Feedback.ToggleOn -> listOf(ChipNote(660, 30), ChipNote(990, 40))
        Feedback.ToggleOff -> listOf(ChipNote(990, 30), ChipNote(660, 40))
        Feedback.Select -> listOf(ChipNote(1320, 20, 0.125f))
        Feedback.Step -> listOf(ChipNote(1760, 12, 0.125f))
        Feedback.Success -> listOf(ChipNote(784, 40), ChipNote(988, 40), ChipNote(1175, 40), ChipNote(1568, 80))
        Feedback.Reject -> listOf(ChipNote(220, 60, 0.5f), ChipNote(196, 90, 0.5f))
        Feedback.LongPress -> listOf(ChipNote(660, 40, 0.25f))
    }

    /** The notes back to back; each gets a 2ms linear attack and a 6ms linear release, so no note clicks. */
    fun render(notes: List<ChipNote>): ShortArray {
        val out = ShortArray(notes.sumOf { samplesFor(it.ms) })
        val attack = samplesFor(ATTACK_MS).toFloat()
        val release = samplesFor(RELEASE_MS).toFloat()
        var at = 0
        for (note in notes) {
            val n = samplesFor(note.ms)
            val period = SAMPLE_RATE.toFloat() / note.hz
            for (i in 0 until n) {
                val env = minOf(1f, i / attack, (n - 1 - i) / release)
                val high = (i % period) / period < note.duty
                out[at + i] = ((if (high) env else -env) * PEAK_SAMPLE).roundToInt().toShort()
            }
            at += n
        }
        return out
    }

    /** One Step blip per 40ms at most, so a fast drag never turns into a buzz. */
    fun stepAllowed(lastNanos: Long?, nowNanos: Long): Boolean =
        lastNanos == null || nowNanos - lastNanos >= STEP_GAP_MS * 1_000_000L
}
