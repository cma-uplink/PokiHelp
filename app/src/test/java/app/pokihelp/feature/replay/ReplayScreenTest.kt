package app.pokihelp.feature.replay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReplayScreenTest {
    private val src = File("src/main/java/app/pokihelp/feature/replay/ReplayScreen.kt").readText()

    @Test fun readSaysWhyItIsOff() {
        assertEquals("Paste a link first", readBlockedReason("", loading = false))
        assertEquals("Paste a link first", readBlockedReason("   ", loading = false))
        assertNull(readBlockedReason("https://replay.pokemonshowdown.com/x", loading = false))
        assertNull(readBlockedReason("", loading = true))
    }

    @Test fun everythingTheReplayShowedIsStillPlaced() {
        for (piece in listOf("Showdown replay link", "Paste a replay link", "Read the replay", "Paste a link", "Problem", "Try again", "You were:",
            "Pick your side to see their sets and save the match.", "Link my team (optional)", "TeamPickerRow(",
            "A linked team adds speed reads against your own builds to their sets.", "PixelTabRow(", "No key moments in this replay.",
            "Pick your side above to see their sets.", "lines are guesses from usage stats", "BestSourceLine(", "Only moves of the same priority",
            "No clear speed reads in this replay.", "Not brought", "From open team sheet", "Nothing revealed.", "Likely rest", "Save match",
            "Open team sheets", "MascotSpot("))
            assertTrue("ReplayScreen lost $piece", piece in src)
    }
}
