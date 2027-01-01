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
                Reason("weak:Ground", "Fixes: Ground weakness", 6.0, Tone.GOOD),
                Reason("role:fakeout", "Fake Out: Incineroar", 5.0, Tone.GOOD),
                Reason("weak:Ice", "Ice: 2\u00A0weak", -3.0, Tone.BAD),
            ),
            diffReasons(before, after),
        )
        assertEquals(1, diffReasons(before, after, limit = 1).size)
        assertEquals(emptyList<Reason>(), diffReasons(after, after))
    }

    @Test fun aChangedLevelReadsAsOneBeforeAfterLine() {
        val before = score(PartScore(Part.TYPE_BALANCE, 6.0, 18.0, listOf(Reason("weak:Ice:2.0", "Ice: 3 weak, 1 resist", -6.0, Tone.BAD))))
        val after = score(PartScore(Part.TYPE_BALANCE, 15.0, 18.0, listOf(Reason("weak:Ice:1.0", "Ice: 3 weak, 2 resist", -3.0, Tone.BAD))))
        assertEquals(listOf(Reason("weak:Ice:1.0", "Ice: 2\u00A0resist now (was 1)", 3.0, Tone.GOOD)), diffReasons(before, after))
        assertEquals(listOf(Reason("weak:Ice:2.0", "Ice: 1\u00A0resist now (was 2)", -3.0, Tone.BAD)), diffReasons(after, before))
    }

    @Test fun pairPlayLinesSayWhatGotBetter() {
        fun of(vararg r: Reason) = score(PartScore(Part.PAIR_PLAY, 5.0, 8.0, r.toList()))
        val behind = Reason("pair:1st · Worlds:31", "Behind 1st · Worlds's likely leads even with Garchomp, Sneasler", -0.4, Tone.WARN)
        val closer = Reason("pair:1st · Worlds:44", "Behind 1st · Worlds's likely leads even with Garchomp, Rillaboom", -0.2, Tone.WARN)
        val taunt = Reason("planb:farigiraf:4", "If Farigiraf is Taunted, your best lead is ahead against 4 of 12 top teams, not 9", -1.0, Tone.WARN)
        val rare = Reason("rare:pelipper", "Rarely brought: Pelipper, 1 of 12 top teams", -0.3, Tone.WARN)
        assertEquals(listOf("Your plan holds up better against Taunt", "Does better against the 1st-place team of Worlds", "Fixes: a rarely brought member"), diffReasons(of(behind, taunt, rare), of()).map { it.text })
        assertEquals(listOf("Does better against the 1st-place team of Worlds"), diffReasons(of(behind), of(closer)).map { it.text })
    }

    @Test fun fastMembersAreNotSpeedControl() {
        fun of(key: String, points: Double) = score(PartScore(Part.SPEED_CONTROL, 5.0, 10.0, listOf(Reason(key, if (key == "speed:none") "No speed control" else "No speed control, but 3 fast members", points, Tone.WARN))))
        assertEquals(listOf("Now 3 fast members, still no speed control"), diffReasons(of("speed:none", -10.0), of("speed:fast", -4.0)).map { it.text })
        assertEquals(listOf("Now nothing that moves first and no speed control"), diffReasons(of("speed:fast", -4.0), of("speed:none", -10.0)).map { it.text })
    }

    @Test fun twoMembersFactsNeverPairUp() {
        val before = score(PartScore(Part.POWER, 8.0, 10.0, listOf(Reason("power:low:a", "A has low base stats", -1.0, Tone.WARN))))
        val after = score(PartScore(Part.POWER, 8.0, 10.0, listOf(Reason("power:low:b", "B has low base stats", -1.0, Tone.WARN))))
        assertEquals(listOf("Fixes: A has low base stats", "B has low base stats"), diffReasons(before, after).map { it.text })
    }
}
