package app.pokihelp.feature.battle

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.OpponentAnswer
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.teamRoster
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleLogicTest {
    private val data = RealData.data
    private val meta = SampleRepository { File("src/main/assets/sample/$it").readText() }.metaTeams()
    private val sun = meta.first().slots // charizard venusaur incineroar whimsicott garchomp kingambit

    @Test fun formatCountsAndMessage() {
        assertEquals(4, pickCount(true)); assertEquals(2, leadCount(true))
        assertEquals(3, pickCount(false)); assertEquals(1, leadCount(false))
        assertEquals("Add at least 4 Pokémon to your team.", tooFewMessage(true))
        assertEquals("Add at least 3 Pokémon to your team.", tooFewMessage(false))
    }

    @Test fun pickerHidesSpeciesSharingANumWithAnotherOfTheirSlots() {
        val roster = teamRoster(data)
        val opp = sixSlots(listOf(TeamSlot(speciesId = "rotomwash"), TeamSlot(speciesId = "garchomp")))
        val forSlot2 = opponentChoices(data, roster, opp, 2).map { it.id }
        assertFalse("rotomheat" in forSlot2) // same num as Rotom-Wash
        assertFalse("garchomp" in forSlot2)
        assertTrue("kingambit" in forSlot2)
        assertTrue("replacing slot 0 may pick another Rotom", "rotomheat" in opponentChoices(data, roster, opp, 0).map { it.id })
        assertTrue("no Megas", roster.none { it.isMega })
    }

    @Test fun samplePresetIgnoresOutOfRange() {
        assertEquals(sixSlots(meta[1].slots), samplePreset(meta, 1))
        assertNull(samplePreset(meta, 99)); assertNull(samplePreset(meta, -1)); assertNull(samplePreset(meta, null))
        assertEquals(6, sixSlots(listOf(TeamSlot())).size)
    }

    @Test fun answerTags() {
        fun tag(best: Int?, m: Matchup?) = answerTag(data, OpponentAnswer(0, best, m, "x"), sun)
        assertEquals(AnswerTag("Beaten by Venusaur", StatusTone.GOOD), tag(1, Matchup.WINS))
        assertEquals(AnswerTag("Speed tie with Garchomp", StatusTone.WARN), tag(4, Matchup.SPEED_TIE))
        assertEquals(AnswerTag("Nobody beats it", StatusTone.BAD), tag(1, Matchup.LOSES))
        assertEquals(AnswerTag("Nobody beats it", StatusTone.BAD), tag(null, null))
        assertEquals(AnswerTag("Nobody beats it", StatusTone.BAD), tag(9, Matchup.WINS))
    }

    @Test fun planViewSortsReasonsIntoSectionsAndMembers() {
        val reasons = listOf(
            Reason("bring:incineroar", "Fake Out and Intimidate"),
            Reason("x", "Bring Garchomp: beats Kingambit"),
            Reason("lead:pair", "Lead Whimsicott and Incineroar: Tailwind on turn 1"),
            Reason("leave:venusaur", "Weak to their Charizard"),
            Reason("y", "Leave Mega Charizard Y: slow"),
            Reason("z", "Good into rain"),
        )
        val plan = BringPlan(listOf(2, 3, 4, 5), listOf(3, 2), listOf(4, 5), 7.0, reasons, emptyList(), emptyList())
        val v = planView(data, plan, sun)
        assertEquals(listOf(2, 3, 4, 5), v.bring.map { it.slot })
        assertEquals(listOf("Fake Out and Intimidate"), v.bring[0].reasons.map { it.text })
        assertEquals(listOf("Beats Kingambit"), v.bring[2].reasons.map { it.text }) // the row names Garchomp
        assertTrue(v.bring[1].reasons.isEmpty())
        assertEquals(listOf(1, 0), v.leave.map { it.slot }.sorted().reversed())
        assertEquals(listOf("Slow"), v.leave.first { it.slot == 0 }.reasons.map { it.text })
        assertEquals(listOf("Weak to their Charizard"), v.leave.first { it.slot == 1 }.reasons.map { it.text })
        assertEquals(listOf("lead:pair"), v.leadReasons.map { it.key })
        assertEquals(listOf("Tailwind on turn 1"), v.leadReasons.map { it.text }) // the names are on the line above
        assertEquals(listOf("z"), v.otherReasons.map { it.key })
        assertEquals(listOf(3, 2), v.lead); assertEquals(listOf(4, 5), v.back)
        assertEquals("Incineroar, Whimsicott, Garchomp, Kingambit", bringLine(data, plan, sun))
    }

    @Test fun matchupsSortBadEvenGoodWithASummary() {
        fun m(i: Int, v: MatchVerdict) = MetaMatchup(i, MetaTeam("t$i", emptyList()), v, 0.5, emptyList(), BringPlan(emptyList(), emptyList(), emptyList(), 0.0, emptyList(), emptyList(), emptyList()))
        val list = listOf(m(0, MatchVerdict.GOOD), m(1, MatchVerdict.BAD), m(2, MatchVerdict.EVEN), m(3, MatchVerdict.GOOD), m(4, MatchVerdict.EVEN), m(5, MatchVerdict.EVEN))
        assertEquals(listOf(1, 2, 4, 5, 0, 3), sortedMatchups(list).map { it.index })
        assertEquals("Good 2 · Even 3 · Bad 1", metaCounts(list))
        assertEquals("Good 0 · Even 0 · Bad 0", metaCounts(emptyList()))
    }

    @Test fun aRowSaysWhetherItIsInYourFour() {
        assertEquals("Garchomp, in your 4", gridRowSpoken("Garchomp", picked = true, pickSize = 4))
        assertEquals("Garchomp", gridRowSpoken("Garchomp", picked = false, pickSize = 4))
    }

    @Test fun undoPutsBackOnlySlotsNobodyFilledSince() {
        val before = sixSlots(listOf(TeamSlot("garchomp"), TeamSlot("kingambit")))
        val now = sixSlots(listOf(TeamSlot(), TeamSlot("pelipper")))
        assertEquals(sixSlots(listOf(TeamSlot("garchomp"), TeamSlot("pelipper"))), restoredOpponents(now, before))
        assertEquals(before, restoredOpponents(EMPTY_SIX, before))
    }
}
