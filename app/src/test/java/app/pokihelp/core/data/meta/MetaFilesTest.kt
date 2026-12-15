package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.tournamentFile
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaFilesTest {
    @Test fun usageFileRoundTripsAndIgnoresUnknownKeys() {
        val f = usageFile()
        val text = GameJson.encodeToString(UsageFile.serializer(), f).replace("{\"schema\"", "{\"extra\":1,\"schema\"")
        assertEquals(f, parseUsageFile(text))
    }

    @Test fun tournamentFileRoundTrips() {
        val f = tournamentFile()
        assertEquals(f, parseTournamentFile(GameJson.encodeToString(TournamentFile.serializer(), f)))
    }

    @Test fun goodFilesHaveNoProblems() {
        assertEquals(emptyList<String>(), usageProblems(usageFile()))
        assertEquals(emptyList<String>(), tournamentProblems(tournamentFile()))
    }

    @Test fun badSchemaNoFormatAndShareOverOneAreProblems() {
        assertTrue(usageProblems(usageFile().copy(schema = 2)).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = null)).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = format(mon("garchomp", 1, 1.2)))).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = format(mon("garchomp", 1, 0.3, items = listOf(Share("lifeorb", 1.5)))))).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = format(mon("garchomp", 1, 0.3, spreads = listOf(SpreadShare("Jolly:0/32/0/0/0/32", -0.1)))))).isNotEmpty())
        assertTrue(tournamentProblems(tournamentFile().copy(schema = 0)).isNotEmpty())
    }

    @Test fun aTeamWithSevenSlotsIsAProblem() {
        val seven = MetaFixtures.team(1, "a", "b", "c", "d", "e", "f", "g")
        assertTrue(tournamentProblems(tournamentFile(tournaments = listOf(MetaFixtures.tournament("x", 8, teams = listOf(seven))))).isNotEmpty())
    }
}
