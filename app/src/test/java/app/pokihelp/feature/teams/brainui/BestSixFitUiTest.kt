package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Best 6 results and their replacements share the picks' fit (owner 2026-12-25). */
class BestSixFitUiTest {
    // The search built a Trick Room team; the replace-a-member list for it leads with picks that fit Trick Room too.
    @Test fun replacementsForATrickRoomBest6FitTrickRoom() {
        val brain = BrainFixtures.usageBrain()
        val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = "torkoal", budgetMs = 20_000))
        val members = brain.membersOf(best.slots)
        for (slot in (1 until 6).filter { Role.TRICK_ROOM !in members[it].roles }) {
            val picks = otherPicks(brain, best, slot, exclude = emptySet(), ownedOnly = false, limit = 8)
            assertTrue(picks.isNotEmpty())
            picks.take(3).forEach { p ->
                val fit = slotFit(data, best.slots.filterIndexed { i, s -> i != slot && s.speciesId != null }, p.candidate.slot)
                assertTrue("${p.speciesId} ${fit.notes.map { it.text }}", !fit.clashes)
            }
        }
    }

    @Test fun membersDoNotAllShowTheSameReason() {
        fun r(text: String, tone: Tone = Tone.GOOD) = Reason(text, text, 0.0, tone)
        val fast = r("Fast"); val late = r("Too fast for Trick Room", Tone.WARN)
        val shown = ownReasonFirst(listOf(listOf(fast, r("a")), listOf(fast, r("a"), r("b")), listOf(fast, r("b"), late), listOf(fast, late), emptyList()))
        assertEquals(listOf("Fast", "a", "b", "Fast", null), shown.map { it.firstOrNull()?.text })
        assertEquals(listOf("a", "Fast", "b"), shown[1].map { it.text })
    }

    @Test fun theSpeedModeLineLeadsUnlessAnAnchorReasonNamesTheMode() {
        fun r(key: String, text: String) = Reason(key, text, 0.0, Tone.GOOD)
        val slow = r("fit:slow", "Slow: moves first under Trick Room")
        val cover = r("anchor:cover:Water", "Covers its Water weakness")
        val pick = MemberPick(1, Candidate(mon("registeel", "bodypress"), false, BuildSource.PROPOSED), listOf(slow, r("a", "a"), r("b", "b")), listOf(cover))
        assertEquals(listOf(slow.text), memberReasons(pick, max = 1).map { it.text })
        assertEquals(listOf(slow.text, cover.text, "a"), memberReasons(pick).map { it.text })
        val setter = pick.copy(anchorReasons = listOf(r("anchor:trickroom", "Sets Trick Room for it")))
        assertEquals(listOf("Sets Trick Room for it"), memberReasons(setter, max = 1).map { it.text })
        assertEquals(listOf("Sets Trick Room for it", slow.text, "a"), memberReasons(setter).map { it.text })
    }
}
