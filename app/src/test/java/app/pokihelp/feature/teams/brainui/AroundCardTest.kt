package app.pokihelp.feature.teams.brainui

import app.pokihelp.RealData
import app.pokihelp.boards.TeamFixtures
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.assertPageHolds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AroundCardTest {
    private val data = RealData.data
    private val adv: CardMeasure = { t, style -> t.length * style.px * 7f / 11 }
    private val six = listOf("incineroar", "garchomp", "sinistcha", "kingambit", "whimsicott", "archaludon").filter { it in data.speciesById }

    private fun team(reasons: (Int) -> List<Reason> = { listOf(Reason("m$it", "Member $it reason")) }, anchorReasons: (Int) -> List<Reason> = { emptyList() }): BestTeam {
        val slots = six.map { TeamSlot(speciesId = it) }
        return BestTeam(
            slots, TeamScore(68.4, emptyList(), Grade.B, 6),
            // Out of slot order on purpose: the card follows the slots.
            slots.mapIndexed { i, s -> MemberPick(i, Candidate(s, true, BuildSource.OWNED_BUILD), reasons(i), anchorReasons(i)) }.reversed(),
            0, false, 10,
        )
    }

    private val sub = "Doubles · Regulation M-D"
    private fun card(t: BestTeam = team(), threats: List<String> = listOf("sneasler", "archaludon", "kingambit")) = aroundCardContent(t, data, "Incineroar", threats, sub)!!

    @Test fun titleAnchorThreePartnersTheOtherTwoAndTheGrade() {
        val c = card()
        assertEquals("Build around Incineroar", c.title)
        assertEquals("Incineroar", c.anchor.name)
        assertEquals(listOf("Garchomp", "Sinistcha", "Kingambit"), c.partners.map { it.name })
        assertEquals(listOf("Whimsicott", "Archaludon"), c.also)
        assertEquals("B", c.grade!!.letter)
        assertEquals("68", c.grade!!.score)
        assertEquals(listOf("Sneasler", "Archaludon", "Kingambit"), c.threats.map { it.name })
    }

    @Test fun theAnchorShowsItsSet() {
        val t = team().let { b -> b.copy(slots = b.slots.mapIndexed { i, s -> if (i == 0) s.copy(item = "sitrusberry", ability = "intimidate", moves = listOf("fakeout", "flareblitz", null, null)) else s }) }
        val c = card(t)
        assertEquals("Sitrus Berry · Intimidate · Serious", c.setLine)
        assertEquals("Fake Out, Flare Blitz", c.moves)
    }

    @Test fun aPartnerKeepsItsFirstReasonWhyItSuitsTheAnchorFirst() {
        val c = card(team(anchorReasons = { if (it == 2) listOf(Reason("a", "Covers its Ground weakness", tone = Tone.GOOD)) else emptyList() }))
        assertEquals("Covers its Ground weakness", c.partners[1].line)
        assertEquals("Member 1 reason", c.partners[0].line)
        assertNull(c.anchor.line)
    }

    @Test fun aPartnerWithNoReasonHasNoLine() {
        val c = card(team(reasons = { emptyList() }), emptyList())
        assertTrue(c.partners.all { it.line == null })
        val l = aroundCardLayout(c, false, adv)
        assertEquals(AROUND_PARTNERS, l.partners.size)
        assertTrue(l.threats.isEmpty() && l.lines.none { it.text == "THREATENED BY" })
    }

    @Test fun theChosenRoleEndsTheSubLine() {
        assertEquals("$sub · ${AnchorRole.LEAD.label}", aroundCardContent(team(), data, "Incineroar", emptyList(), sub, AnchorRole.LEAD)!!.sub)
    }

    @Test fun threatsAreTheAnchorsOwnLostDuelsWorstFirst() {
        val brain = BrainFixtures.usageBrain()
        val anchor = TeamFixtures.rain[1]
        val ids = aroundThreats(brain, anchor)
        val foes = brain.context.threatSource().slots
        val tones = ids.map { id -> matchupGrid(brain.bringFour(listOf(anchor), listOf(foes.first { it.speciesId == id })).board)!!.cells[0][0].tone }
        assertTrue(ids.size in 1..AROUND_THREATS)
        assertTrue(tones.toString(), tones.all { it == GridTone.WEAK || it == GridTone.BAD })
        assertEquals(tones.sortedDescending(), tones)
    }

    @Test fun layoutKeepsEveryLineOnThePageAndEachReasonOnItsRow() {
        val long = "Covers its Ground weakness and brings Tailwind for the slower half of the team when it matters most"
        val l = aroundCardLayout(card(team(reasons = { listOf(Reason("m", long)) })), dark = false, adv)
        assertEquals(1 + AROUND_PARTNERS + AROUND_THREATS, l.ops.filterIsInstance<CardOp.Sprite>().size)
        assertPageHolds(l, adv)
        val reasons = l.lines.filter { it.text.startsWith("Covers") }
        assertEquals(AROUND_PARTNERS, reasons.size)
        reasons.forEachIndexed { i, t -> assertTrue(t.y >= l.partners[i].y && t.y + t.style.lineHeight <= l.partners[i].bottom) }
        val boxes = l.partners + l.threats
        for (i in boxes.indices) for (j in i + 1 until boxes.size) assertFalse(boxes[i].overlaps(boxes[j]))
    }
}
