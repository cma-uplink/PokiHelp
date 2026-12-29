package app.pokihelp.feature.dex

import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.feature.meta.LADDER_NOTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Item 14: the Usage tab's note leaves the top of the tab. Smogon's goes into the footer line's details; live data's behind a "?". */
class UsageNotesTest {
    private fun view(source: String = "Smogon · Reg M-C · 1630+", label: String = "Smogon", rankOnly: Boolean = false, notInLive: Boolean = false, reg: String? = null) =
        UsageView("Doubles", label, source, "https://www.smogon.com/stats/", "2026-12-01", reg, null, null, rankOnly = rankOnly, notInLiveList = notInLive)

    @Test fun eachNoteIsItsOwnSentence() {
        assertEquals(listOf(LADDER_NOTE, "Reg M-B data.", "Updated 1 Dec 2026."), usageNotes(view(reg = "Reg M-B data.")))
        assertEquals(listOf(LIVE_SHARES_NOTE), usageNotes(view(rankOnly = true)))
        assertEquals(emptyList<String>(), usageNotes(view(notInLive = true))) // no shares follow, so no note about them
    }

    /** The empty tab names the real reason: "too few teams" only for a usage file. */
    @Test fun anEmptyTabSaysWhy() {
        assertEquals("Too few teams use it", noUsageReason(view()))
        assertEquals(NOT_IN_LIVE_LIST, noUsageReason(view(notInLive = true)))
        assertEquals("It isn't in Champions yet", noUsageReason(view(notInLive = true).copy(upcoming = true)))
    }

    @Test fun onlyAFileSourceLineCarriesTheNotes() {
        assertTrue(notesInSourceLine(view()))
        assertFalse(notesInSourceLine(view(source = "$BATTLE_DATA_CREDIT · updated 24 Dec 2026", rankOnly = true))) // the live credit block has no details
        assertFalse(notesInSourceLine(view(label = SAMPLE_LABEL))) // the Sample tag has none either
    }
}
