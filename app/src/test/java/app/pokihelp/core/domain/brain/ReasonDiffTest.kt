package app.pokihelp.core.domain.brain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReasonDiffTest {
    private fun score(vararg parts: PartScore) = TeamScore(parts.sumOf { it.points }, parts.toList(), null, 6)

    @Test fun newGainsFixedLossesAndNewLossesBiggestFirst() {
        val before = score(
            PartScore(Part.TYPE_BALANCE, 12.0, 18.0, listOf(Reason("weak:Ground", "Ground: 3 weak", -6.0, Tone.BAD))),
            PartScore(Part.FAKE_OUT, 0.0, 5.0, listOf(Reason("fakeout:none", "No Fake Out", -5.0, Tone.BAD))),
            PartScore(Part.POWER, 8.0, 10.0, listOf(Reason("power:avg", "Average base stats 541"))),
        )
        val after = score(
            PartScore(Part.TYPE_BALANCE, 15.0, 18.0, listOf(Reason("weak:Ice", "Ice: 2 weak", -3.0, Tone.BAD))),
            PartScore(Part.FAKE_OUT, 5.0, 5.0, listOf(Reason("role:fakeout", "Fake Out: Incineroar", 5.0, Tone.GOOD), Reason("fakeout:none", "No Fake Out", -5.0, Tone.BAD))),
            PartScore(Part.POWER, 8.0, 10.0, listOf(Reason("power:avg", "Average base stats 530"))),
        )
        assertEquals(
            listOf(
                Reason("weak:Ground", "Fixes: Ground: 3 weak", 6.0, Tone.GOOD),
                Reason("role:fakeout", "Fake Out: Incineroar", 5.0, Tone.GOOD),
                Reason("weak:Ice", "Ice: 2 weak", -3.0, Tone.BAD),
            ),
            diffReasons(before, after),
        )
        assertEquals(1, diffReasons(before, after, limit = 1).size)
        assertEquals(emptyList<Reason>(), diffReasons(after, after))
    }
}
