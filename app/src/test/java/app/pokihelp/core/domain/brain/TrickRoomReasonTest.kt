package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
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
        assertEquals(Nature.CALM, a.nature); assertEquals(0, a.sp.spe)
        assertTrue(a.spReasons.map { it.text }.toString(), "Trick Room: no Speed SP" in a.spReasons.map { it.text })
        assertTrue(a.spReasons.first().text.startsWith("Most used spread"))
    }

    @Test fun natureAndStatPointsDoNotShowTheSameLine() {
        val a = usageBrain().buildFor(six(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", ability = "armortail")), 0)
        assertNotEquals(a.natureReasons.first().text, a.spReasons.first().text)
        assertTrue(a.natureReasons.first().text, a.natureReasons.first().text.startsWith("Nature of the most used spread"))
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
