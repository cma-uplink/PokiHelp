package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Set builder follow-ups 1 and 2 (final gate): the normal tips say why Speed is 0, and nature and Stat Points don't repeat one line. */
class TrickRoomReasonTest {
    @Test fun aUsageSpreadOnATrickRoomSetNamesTheSpeedReason() {
        val a = usageBrain().buildFor(six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")), 0)
        assertEquals(Nature.BOLD, a.nature); assertEquals(0, a.sp.spe) // 0.18.0 B2: the most used nature, Bold
        assertTrue(a.spReasons.map { it.text }.toString(), "Trick Room: no Speed SP" in a.spReasons.map { it.text })
        assertTrue(a.spReasons.first().text.startsWith("Bold's most used spread"))
    }

    @Test fun natureAndStatPointsDoNotShowTheSameLine() {
        val a = usageBrain().buildFor(six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")), 0)
        assertNotEquals(a.natureReasons.first().text, a.spReasons.first().text)
        assertTrue(a.natureReasons.first().text, a.natureReasons.first().text.startsWith("Most used nature: Bold"))
    }

    @Test fun anEmptySetBorrowsNoTrickRoom() { // 0.18.0 B3: Whimsicott learns Trick Room and Tailwind, base Speed 116
        val m = data.movesById
        val row = SlotUsage(listOf(m.getValue("trickroom") to 0.6), emptyList(), emptyList(), emptyList(), emptyList(),
            live = false, source = "Test", pairingGuessed = false)
        val adv = BuildAdvisor(data, true, brain().threats, usageFor = { row })
        val empty = mon("whimsicott", ability = "prankster") // no moves, no teammates: nobody is slow, nobody sets Trick Room
        val needs = adv.needs(emptyList())
        val score = adv.placeScorer(empty, 0, needs)!!
        val tailwind = score(m.getValue("tailwind"), true); val tr = score(m.getValue("trickroom"), true)
        assertTrue(tailwind.value > 0.0); assertTrue(tailwind.reasons.none { "Clashes with Trick Room" in it.text })
        assertTrue(tr.reasons.toString(), tr.reasons.none { "slow team" in it.text })
        assertTrue(adv.valueOnSlot(empty, m.getValue("tailwind"), needs) > 0.0)
        val texts = adv.placeOptions(empty, needs).flatMap { p -> p.options.flatMap { it.reasons } }.map { it.text }
        assertTrue(texts.toString(), texts.none { "slow team" in it || "Clashes with Trick Room" in it })
    }

    @Test fun anEmptySetStillTakesItsUsageRoleForNatureAndSp() { // the borrowing completeBuild keeps: an empty set's nature reads usage
        val m = data.movesById
        val row = SlotUsage(listOf(m.getValue("trickroom") to 0.9), emptyList(), emptyList(), emptyList(), emptyList(),
            live = false, source = "Test", pairingGuessed = false)
        val adv = BuildAdvisor(data, true, brain().threats, usageFor = { row })
        val p = adv.completeBuild(mon("farigiraf", ability = "armortail"), emptyList(), adv.needs(emptyList()))
        assertEquals(0, p.slot.sp.spe); assertNotEquals(Stat.SPE, p.slot.nature.plus)
    }

    @Test fun aSpreadThatFightsTheSetterIsFlagged() {
        val modest = Nature.MODEST to Stats(4, 0, 0, 32, 0, 30)
        val row = SlotUsage(emptyList(), emptyList(), emptyList(), emptyList(), listOf(modest), live = false, source = "Test", pairingGuessed = false, spreadShares = listOf(0.1))
        val adv = BuildAdvisor(data, true, brain().threats, usageFor = { row })
        val slot = mon("gengar", "trickroom", "shadowball", "sludgebomb", "protect")
        val p = adv.completeBuild(slot, slot.moves.mapNotNull { it?.let(data.movesById::get) }, adv.needs(emptyList()))
        val warn = p.spReasons.first { it.tone == Tone.WARN }
        assertEquals("Sets Trick Room, but this spread puts 30 SP in Speed", warn.text)
    }
}
