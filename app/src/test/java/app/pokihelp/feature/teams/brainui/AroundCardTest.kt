package app.pokihelp.feature.teams.brainui

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardSpec
import app.pokihelp.feature.teams.share.SharePreview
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

    private val profile = AnchorProfile(
        "incineroar", null,
        listOf("Fake Out", "Intimidate", "Parting Shot pivot", "Burns through Knock Off").map { Reason("s:$it", it, tone = Tone.GOOD) },
        emptyList(), emptyList(),
    )

    @Test fun titleAnchorFivePartnersAndTheGrade() {
        val card = aroundCardContent(team(), data, "Incineroar", profile, "Doubles · Reg M-D · 25 Dec 2026")!!
        assertEquals("Built around Incineroar", card.title)
        assertEquals("Incineroar", card.anchor.name)
        assertEquals(5, card.partners.size)
        assertEquals(listOf("Garchomp", "Sinistcha", "Kingambit", "Whimsicott", "Archaludon").take(six.size - 1), card.partners.map { it.name })
        assertEquals("B", card.grade)
        assertEquals("68 of 100", card.gradeLine)
        assertEquals(listOf("Fake Out", "Intimidate", "Parting Shot pivot"), card.strengths)
    }

    @Test fun aPartnerKeepsItsFirstReasonWhyItSuitsTheAnchorFirst() {
        val card = aroundCardContent(team(anchorReasons = { if (it == 2) listOf(Reason("a", "Covers its Ground weakness", tone = Tone.GOOD)) else emptyList() }), data, "Incineroar", null, "")!!
        assertEquals("Covers its Ground weakness", card.partners[1].line)
        assertEquals("Member 1 reason", card.partners[0].line)
        assertNull(card.anchor.line)
        assertTrue(card.strengths.isEmpty())
    }

    @Test fun aPartnerWithNoReasonHasNoLine() {
        val card = aroundCardContent(team(reasons = { emptyList() }), data, "Incineroar", null, "")!!
        assertTrue(card.partners.all { it.line == null })
        val l = aroundCardLayout(card, false, adv)
        assertEquals(5, l.partners.size)
    }

    @Test fun layoutKeepsEveryLineOnOneLineInsideTheCard() {
        val long = "Covers its Ground weakness and brings Tailwind for the slower half of the team when it matters most"
        val card = aroundCardContent(team(reasons = { listOf(Reason("m", long)) }), data, "Incineroar", profile, "Doubles · Reg M-D · 25 Dec 2026")!!
        val l = aroundCardLayout(card, dark = false, adv)
        assertEquals(6, l.ops.filterIsInstance<CardOp.Sprite>().size)
        for (t in l.lines) {
            assertTrue(t.text, t.x >= CardSpec.MARGIN && t.x + adv(t.text, t.style) <= l.width - CardSpec.MARGIN)
            assertTrue(t.text, t.y >= 0 && t.y + t.style.lineHeight <= l.height)
        }
        val reasons = l.lines.filter { it.text.startsWith("Covers") }
        assertEquals(5, reasons.size)
        assertTrue(reasons.all { it.text.endsWith("…") })
        // Each reason stays in its partner's panel.
        reasons.forEachIndexed { i, t -> assertTrue(t.x + adv(t.text, t.style) <= l.partners[i].right && t.y >= l.partners[i].y && t.y + t.style.lineHeight <= l.partners[i].bottom) }
        // The grade sits in its tile, beside the anchor's name.
        val grade = l.lines.single { it.text == "B" }
        assertTrue(l.grade.contains(app.pokihelp.feature.teams.share.CardRect(grade.x, grade.y, adv("B", grade.style).toInt(), grade.style.lineHeight)))
        assertTrue(l.anchor.contains(l.grade))
        for (i in l.partners.indices) assertFalse(l.anchor.overlaps(l.partners[i]))
    }

    /** The real layout drawn with AWT for the controller's eyes: build/art-preview/around-card*.png. */
    @Test fun writesAPreview() {
        val preview = SharePreview()
        val reasons = listOf(
            "Covers its Water weakness", "Brings Trick Room", "Answers Fairy types", "Redirects attacks with Rage Powder", "Adds Tailwind",
        )
        val card = aroundCardContent(team(reasons = { listOf(Reason("m$it", reasons.getOrElse(it - 1) { "Fake Out" })) }), data, "Incineroar", profile, "Doubles · Reg M-D · 25 Dec 2026")!!
        val l = aroundCardLayout(card, false, preview.measure)
        preview.drawPage(l, "around-card.png")
        preview.drawPage(aroundCardLayout(card, true, preview.measure), "around-card-dark.png")
        for (t in l.lines) assertTrue(t.text, t.x + preview.measure(t.text, t.style) <= l.width - CardSpec.MARGIN)
    }
}
