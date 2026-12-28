package app.pokihelp.feature.teams.brainui

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.parseTournamentFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class TournamentSetsTest {
    private val data = RealData.data
    private val tours = parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText())

    @Test fun farigirafTopEightSets() {
        val t = tournamentSets("farigiraf", tours, true, data)!!
        assertEquals(TournamentSets("Limitless", 12, 17, "2026-12-02", "2026-12-18", t.moves), t)
        assertEquals("Top 8 at 12 Limitless events (2–18 Dec)", tournamentHeadline(t))
        assertEquals("Trick Room 17/17, Psychic 13/17, Helping Hand 12/17, Protect 12/17, …", tournamentMoveLine(t, data))
    }

    @Test fun noSetsNoBlock() {
        assertNull(tournamentSets("clawitzer", tours, true, data))
        assertNull(tournamentSets("farigiraf", null, true, data))
    }

    @Test fun singlesHasNoTournamentBlock() = assertNull(tournamentSets("farigiraf", tours, false, data))

    @Test fun sampleFileSaysSample() = assertEquals(SAMPLE_LABEL, tournamentSets("farigiraf", tours.copy(label = SAMPLE_LABEL), true, data)!!.label)
}
