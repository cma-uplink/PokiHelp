package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.parseUsageFile
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.18.0 labels #10: the picker's "Used" order and its source note follow live ranks when they are shown, else the usage file. */
class PickerUsedSourceTest {
    private val file = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText())
    private val ranks = format(mon("incineroar", 1, 0.0), mon("garchomp", 2, 0.0), mon("sneasler", 3, 0.0)).copy(rankOnly = true)
    private val live = LiveRankings(ranks, "2026-12-22", 0L)

    @Test fun liveRanksNameTheExactCreditAndNoSmogon() {
        val note = pickerUsedNote(PickerSources(true, file, live = live))
        note as UsedNote.Live
        assertEquals(BATTLE_DATA_CREDIT, note.lines.credit)
        assertEquals("Doubles · updated 22 Dec 2026", note.lines.detail)
        assertFalse(note.text, "Smogon" in note.text)
        assertEquals("Singles · updated 22 Dec 2026", (pickerUsedNote(PickerSources(false, file, live = live)) as UsedNote.Live).lines.detail)
    }

    @Test fun withoutLiveRanksTheFileSaysItsMonth() {
        val note = pickerUsedNote(PickerSources(true, file)) as UsedNote.File
        assertEquals("Share of Doubles ladder teams. Smogon, Nov 2026.", note.text)
        assertEquals(UsedNote.Sample, pickerUsedNote(PickerSources(true, file.copy(label = SAMPLE_LABEL))))
        assertEquals("There are no usage numbers for Singles yet.", (pickerUsedNote(PickerSources(false, null)) as UsedNote.None).text)
    }

    @Test fun liveRanksOrderTheUsedSort() {
        val s = PickerSources(true, file, live = live)
        assertEquals(ranks, s.usageFormat)
        val used = usedNumbers(s.usageFormat)
        assertEquals(listOf("incineroar", "garchomp", "sneasler"), used.keys.toList())
        assertEquals(listOf("#1", "#2", "#3"), used.values.map { it.value })
        assertEquals(listOf("Rank 1", "Rank 2", "Rank 3"), rankNumbers(s.usageFormat).values.map { it.value })
        assertEquals("Rank 2", usageCaption(s.usageFormat, "garchomp")) // live has places, never a share
        // Live ranks still weigh in on Fits my team: by rank, never all zero.
        val shares = usageShares(s.usageFormat)
        assertTrue(shares.values.all { it > 0.0 }); assertTrue(shares.getValue("incineroar") > shares.getValue("sneasler"))
    }
}
