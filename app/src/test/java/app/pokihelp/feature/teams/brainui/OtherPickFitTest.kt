package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.PLAN_CLASH_RANK
import app.pokihelp.core.domain.brain.PLAN_FIT_RANK
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Other picks read the team's fit (owner 2026-12-25): a fast Intimidate user does not fit a Trick Room team. */
class OtherPickFitTest {
    private val hatterene = mon("hatterene", "trickroom", "dazzlinggleam")
    private val pelipper = mon("pelipper", "tailwind", "hurricane")

    @Test fun trickRoomFavoursSlowAndWarnsFast() {
        val team = listOf(hatterene)
        val slow = slotFit(data, team, mon("torkoal", "heatwave"))
        assertEquals(listOf("Slow: moves first under Trick Room"), slow.notes.map { it.text })
        assertEquals(PLAN_FIT_RANK, slow.rank, 1e-9)
        val fast = slotFit(data, team, mon("salamence", "dragonclaw"))
        assertEquals(listOf("Too fast for Trick Room"), fast.notes.map { it.text })
        assertTrue(fast.rank < PLAN_CLASH_RANK)
        assertTrue(fast.clashes)
        val mid = slotFit(data, team, mon("luxray", "wildcharge")) // base 70: no line, a small drop
        assertTrue(mid.notes.isEmpty() && mid.rank < 0 && mid.rank > PLAN_CLASH_RANK)
        assertTrue(slotFit(data, listOf(mon("garchomp", "earthquake")), mon("salamence", "dragonclaw")).notes.isEmpty())
    }

    @Test fun tailwindFavoursFastAndWarnsAFastTrickRoomSetter() {
        assertEquals(listOf("Fast: makes the most of Tailwind"), slotFit(data, listOf(pelipper), mon("salamence", "dragonclaw")).notes.map { it.text })
        val clash = slotFit(data, listOf(pelipper), mon("indeedee", "trickroom", "psychic"))
        assertEquals(listOf("Trick Room clashes with Tailwind"), clash.notes.map { it.text })
        assertEquals(PLAN_CLASH_RANK, clash.rank, 1e-9)
        // A slow setter is a second mode, not a clash.
        assertEquals(listOf("Trick Room as a second mode"), slotFit(data, listOf(pelipper), hatterene).notes.map { it.text })
    }

    @Test fun aFastMemberOnATrickRoomTeamSaysWhyItIsThere() {
        val slots = listOf(mon("torkoal", "eruption"), mon("salamence", "dragonclaw"), hatterene)
        val note = memberFitNote(data, slots, 1)
        assertEquals("Too fast for Trick Room", note?.text)
        assertNull(memberFitNote(data, slots, 0)) // slow fits: no extra line on the card
        val pick = MemberPick(1, Candidate(slots[1], false, BuildSource.PROPOSED), listOf("a", "b", "c").map { Reason(it, it, 0.0, Tone.GOOD) })
        assertEquals(listOf("a", "b", "Too fast for Trick Room"), memberReasons(pick, note).map { it.text })
        assertEquals(listOf("a", "b", "c"), memberReasons(pick).map { it.text })
        // With Tailwind too the team has two modes: the fast member is the backup and says so.
        val dual = slots + pelipper
        assertEquals("Fast option for when Trick Room ends", memberFitNote(data, dual, 1)?.text)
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
        for ((i, f) in picks.withIndex()) if (f.note?.text == "Too fast for Trick Room") {
            picks.drop(i + 1).filter { it.note?.text == "Slow: moves first under Trick Room" }
                .forEach { s -> assertTrue("${f.speciesId} ${f.change} vs ${s.speciesId} ${s.change}", f.change >= s.change + 4) }
        }
        // One of a male and female form at most.
        assertTrue(picks.count { it.speciesId.startsWith("indeedee") } <= 1)
    }
}
