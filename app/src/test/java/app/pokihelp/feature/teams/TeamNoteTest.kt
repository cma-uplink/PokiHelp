package app.pokihelp.feature.teams

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A copied team's standings address shows as a link, never as a 60-character word in the note box, and edits keep it. */
class TeamNoteTest {
    private val link = "https://play.limitlesstcg.com/tournament/6b1fdab4d3a8bbad6366971b/standings"

    @Test fun theLinkLeavesTheText() {
        assertEquals(TeamNote("From Limitless. A spread.", link), splitNote("From Limitless. A spread.\n$link"))
        assertEquals(TeamNote("From Limitless. A spread.", link), splitNote("From Limitless: $link. A spread.")) // copied before the link had its own line
        assertEquals(TeamNote("Lead Rillaboom", null), splitNote("Lead Rillaboom"))
        assertEquals(TeamNote("See https://example.com/a", null), splitNote("See https://example.com/a"))
    }

    @Test fun typingKeepsTheTextAsTypedAndTheLink() {
        for (text in listOf("Lead ", "Lead\n", "", "Lead Rillaboom")) assertEquals(TeamNote(text, link), splitNote(noteWithLink(text, link)))
        val long = noteWithLink("x".repeat(2000), link)
        assertEquals(NOTE_MAX_CHARS, long.length)
        assertTrue(long.endsWith("\n$link"))
    }
}
