package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.SpeedPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Other picks read the team's speed plan (owner 2026-12-25): a fast Intimidate user does not fit a Trick Room team. */
class OtherPickFitTest {
    private val hatterene = mon("hatterene", "trickroom", "dazzlinggleam")
    private val pelipper = mon("pelipper", "tailwind", "hurricane")

    @Test fun aSetterDecidesThePlan() {
        assertEquals(SpeedPlan.TRICK_ROOM, pickPlan(listOf(hatterene, mon("garchomp", "earthquake"))))
        assertEquals(SpeedPlan.TAILWIND, pickPlan(listOf(pelipper)))
        assertEquals(SpeedPlan.NONE, pickPlan(listOf(hatterene, pelipper)))
        assertEquals(SpeedPlan.NONE, pickPlan(listOf(mon("garchomp", "earthquake"))))
    }

    @Test fun trickRoomFavoursSlowAndExplainsFast() {
        val slow = speedNote(data, SpeedPlan.TRICK_ROOM, mon("torkoal", "heatwave"))
        assertEquals("Slow: moves first under Trick Room", slow.note?.text)
        assertEquals(PLAN_FIT_RANK, slow.rank)
        val fast = speedNote(data, SpeedPlan.TRICK_ROOM, mon("salamence", "dragonclaw"))
        assertEquals("Fast: for when Trick Room ends", fast.note?.text)
        assertEquals(PLAN_CLASH_RANK, fast.rank)
        assertNull(speedNote(data, SpeedPlan.TRICK_ROOM, mon("luxray", "wildcharge")).note) // base 70: neither
        assertNull(speedNote(data, SpeedPlan.NONE, mon("salamence", "dragonclaw")).note)
    }

    @Test fun tailwindFavoursFastAndWarnsATrickRoomSetter() {
        assertEquals("Fast: makes the most of Tailwind", speedNote(data, SpeedPlan.TAILWIND, mon("salamence", "dragonclaw")).note?.text)
        val clash = speedNote(data, SpeedPlan.TAILWIND, hatterene)
        assertEquals("Trick Room clashes with Tailwind", clash.note?.text)
        assertEquals(PLAN_CLASH_RANK, clash.rank)
    }

    @Test fun aFastMemberOnATrickRoomTeamSaysWhyItIsThere() {
        val slots = listOf(mon("torkoal", "eruption"), mon("salamence", "dragonclaw"), hatterene)
        val note = memberSpeedNote(data, slots, 1)
        assertEquals("Fast: for when Trick Room ends", note?.text)
        assertNull(memberSpeedNote(data, slots, 0)) // slow fits: no extra line on the card
        val pick = app.pokihelp.core.domain.brain.MemberPick(1, app.pokihelp.core.domain.brain.Candidate(slots[1], false, app.pokihelp.core.domain.brain.BuildSource.PROPOSED),
            listOf("a", "b", "c").map { app.pokihelp.core.domain.brain.Reason(it, it, 0.0, app.pokihelp.core.domain.brain.Tone.GOOD) })
        assertEquals(listOf("a", "b", "Fast: for when Trick Room ends"), memberReasons(pick, note).map { it.text })
        assertEquals(listOf("a", "b", "c"), memberReasons(pick).map { it.text })
    }

    @Test fun onATrickRoomTeamAFastPickOnlyLeadsWhenItScoresClearlyHigher() {
        val brain = BrainFixtures.brain()
        val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = "torkoal"))
        val setter = best.slots.indexOfFirst { "trickroom" in it.moves }
        assertTrue(best.slots.toString(), setter >= 0)
        val slot = (1 until 6).first { it != setter }
        val picks = otherPicks(brain, best, slot, exclude = emptySet(), ownedOnly = false, limit = 8)
        assertTrue(picks.isNotEmpty())
        picks.zipWithNext().forEach { (a, b) -> assertTrue("$a before $b", a.change + a.rank >= b.change + b.rank) }
        for ((i, f) in picks.withIndex()) if (f.note?.text == "Fast: for when Trick Room ends") {
            picks.drop(i + 1).filter { it.note?.text == "Slow: moves first under Trick Room" }
                .forEach { s -> assertTrue("${f.speciesId} ${f.change} vs ${s.speciesId} ${s.change}", f.change >= s.change + 4) }
        }
    }
}
