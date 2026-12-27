package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Improve team's search (owner 2026-12-26 "stuck at 76"): two changes that only pay together, options that trade a little score for a
 * fix, and the line on what holds the score back. A fake brain scores teams by a fixed rule, so each case is exact.
 */
class ImproveSearchTest {
    /**
     * Garchomp in slot 1 or Incineroar in slot 2 alone costs a point; both together add ten. Rillaboom in slot 3 adds Fake Out but
     * costs six points of Power: one point down in all.
     */
    private class FakeBrain : TeamBrain by StubTeamBrain(BrainFixtures.brain().context) {
        val swaps = mapOf(0 to "garchomp", 1 to "incineroar", 2 to "rillaboom")

        override fun score(slots: List<TeamSlot>): TeamScore {
            val a = slots.getOrNull(0)?.speciesId == "garchomp"
            val b = slots.getOrNull(1)?.speciesId == "incineroar"
            val rilla = slots.any { it.speciesId == "rillaboom" }
            val total = (if (a && b) 60.0 else if (a || b) 49.0 else 50.0) - (if (rilla) 1.0 else 0.0)
            val fake = PartScore(
                Part.FAKE_OUT, if (rilla) 5.0 else 0.0, 5.0,
                listOf(if (rilla) Reason("fakeout:ok", "Fake Out: Rillaboom", 0.0, Tone.GOOD) else Reason("fakeout:none", "No Fake Out", -5.0, Tone.BAD)),
            )
            val power = PartScore(Part.POWER, if (rilla) 4.0 else 10.0, 10.0, if (rilla) listOf(Reason("power:low:rillaboom", "Rillaboom has low base stats", -6.0, Tone.WARN)) else emptyList())
            // The rest is full: only Fake Out and Power can hold the team back.
            val rest = (total - fake.points - power.points).let { PartScore(Part.TYPE_BALANCE, it, it, emptyList()) }
            return TeamScore(total, listOf(rest, fake, power), null, slots.count { it.speciesId != null })
        }

        override fun fillGaps(slots: List<TeamSlot>, role: Role?, limit: Int, checkCancel: () -> Unit): GapFill {
            val target = slots.indexOfFirst { it.speciesId == null }
            val id = swaps[target] ?: return GapFill(emptyList(), emptyList(), 0)
            return GapFill(emptyList(), listOf(Suggestion(Candidate(mon(id, "protect"), false, BuildSource.PROPOSED), 0.0, emptyList())), 0)
        }

        override fun itemsFor(slots: List<TeamSlot>, slot: Int, limit: Int) = ItemAdvice(emptyList(), null)
    }

    private val team = listOf("clawitzer", "grimmsnarl", "heatran", "sylveon", "rhyperior", "meganium").map { mon(it, "protect") }

    @Test fun twoChangesThatOnlyPayTogetherAreFound() {
        val brain = FakeBrain()
        val r = improveTeam(brain, team, emptySet(), null) {}
        assertEquals(60.0, r.after, 1e-9)
        assertEquals(listOf("Garchomp", "Incineroar"), r.changes.map { it.to })
        // Each one alone is worth nothing: together they add ten, and each row's gain says what dropping it would cost.
        assertTrue(r.changes.all { it.gain > 10.0 })
        assertEquals(60.0, brain.score(applyChanges(team, r.changes)).total, 1e-9)
    }

    @Test fun aSwapThatCostsALittleButFixesAGapIsAnOption() {
        val r = improveTeam(FakeBrain(), team, emptySet(), null) {}
        val option = r.options.single()
        assertEquals("Rillaboom", option.to)
        assertEquals(-1.0, option.gain, 1e-9)
        assertEquals("Adds Fake Out · Costs: Rillaboom has low base stats", option.reason)
        // Taking it gives the score it said.
        assertEquals(59.0, FakeBrain().score(applyChanges(team, r.changes + option)).total, 1e-9)
    }

    @Test fun whatHoldsTheScoreBackIsNamed() {
        val r = improveTeam(FakeBrain(), team, setOf(0, 1), null) {}
        assertTrue(r.changes.isEmpty())
        val held = r.heldBack.single()
        assertEquals(Part.FAKE_OUT, held.part)
        assertEquals("No Fake Out", held.text)
        assertTrue(held.movable)
        assertEquals("Held back by: No Fake Out (−5). Each fix costs as much elsewhere.", heldBackLine(r.heldBack, true))
        assertEquals("Rillaboom", r.options.single().to)
    }

    @Test fun theHeldBackLineSaysWhyTheSearchStopped() {
        val fake = HeldBack(Part.FAKE_OUT, "No Fake Out", 5.0, movable = false)
        val weak = HeldBack(Part.TYPE_BALANCE, "Steel: 3 weak, 2 resist", 2.06, movable = true)
        assertEquals("Held back by: No Fake Out (−5), Steel: 3 weak, 2 resist (−2.1).", heldBackLine(listOf(fake, weak), noGain = false))
        assertEquals(
            "Held back by: No Fake Out (−5), Steel: 3 weak, 2 resist (−2.1). No change tried fixes No Fake Out; the other fixes cost as much elsewhere.",
            heldBackLine(listOf(fake, weak), noGain = true),
        )
        assertEquals("Held back by: No Fake Out (−5). No change tried fixes it.", heldBackLine(listOf(fake), noGain = true))
        assertEquals(
            "Held back by: Steel: 3 weak, 2 resist (−2.1), Steel: 3 weak, 2 resist (−2.1). No single change fixes these without costing as much elsewhere.",
            heldBackLine(listOf(weak, weak), noGain = true),
        )
        assertNull(heldBackLine(emptyList(), noGain = true))
    }

    @Test fun optionReasonsSayWhatTheyFixAndCost() {
        val fix = Reason("a", "Adds Fake Out", 5.0, Tone.GOOD)
        val fix2 = Reason("b", "Fixes: Ground weakness", 1.0, Tone.GOOD)
        val cost = Reason("c", "No Intimidate", -5.0, Tone.BAD)
        assertEquals("Adds Fake Out · Fixes: Ground weakness · Costs: No Intimidate", optionReason(listOf(fix, fix2, fix), listOf(cost)))
        assertEquals("Adds Fake Out", optionReason(listOf(fix), emptyList()))
    }
}
